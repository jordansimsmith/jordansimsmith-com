import argparse
import json
import mimetypes
import os
import subprocess
import tempfile
import uuid
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

import boto3


def build_artifacts(workspace_root, roots):
    labels = set()
    for root in roots:
        labels.update(root["artifacts"].values())
        for image in root.get("images", {}).values():
            labels.update([image["push"], image["digest"]])
        if "site" in root:
            labels.add(root["site"]["build"])
    if not labels:
        raise ValueError("Selected paths contain no deployable artifacts")

    subprocess.run(["bazel", "build", *sorted(labels)], cwd=workspace_root, check=True)
    result = subprocess.run(
        [
            "bazel",
            "cquery",
            f"set({' '.join(sorted(labels))})",
            "--output=starlark",
            "--starlark:expr=json.encode([str(target.label), [file.path for file in target.files.to_list()]])",
        ],
        cwd=workspace_root,
        capture_output=True,
        text=True,
        check=True,
    )
    outputs = {}
    for line in result.stdout.splitlines():
        label, files = json.loads(line)
        (output,) = files
        outputs[label.lstrip("@")] = workspace_root / output
    return {label: outputs[label] for label in labels}


def push_image(workspace_root, image, outputs):
    ecr = boto3.session.Session().client("ecr", region_name=image["region"])
    repository_uri = ecr.describe_repositories(repositoryNames=[image["repository"]])[
        "repositories"
    ][0]["repositoryUri"]
    authorization = ecr.get_authorization_token()["authorizationData"][0]
    registry = repository_uri.split("/", 1)[0]
    temporary_directory = workspace_root / "tmp"
    temporary_directory.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(
        prefix="deploy-ecr-", dir=temporary_directory
    ) as config:
        (Path(config) / "config.json").write_text(
            json.dumps(
                {"auths": {registry: {"auth": authorization["authorizationToken"]}}}
            )
        )
        environment = {
            key: value
            for key, value in os.environ.items()
            if key not in ("RUNFILES_DIR", "RUNFILES_MANIFEST_FILE")
        }
        environment["DOCKER_CONFIG"] = config
        subprocess.run(
            [str(outputs[image["push"]]), "--repository", repository_uri],
            cwd=workspace_root,
            env=environment,
            check=True,
        )
    digest = outputs[image["digest"]].read_text().strip()
    return f"{repository_uri}@{digest}"


def deploy_function(name, code):
    lambda_client = boto3.session.Session().client(
        "lambda", region_name="ap-southeast-2"
    )
    alias = lambda_client.get_alias(FunctionName=name, Name="live")
    configuration = lambda_client.get_function_configuration(FunctionName=name)
    version = lambda_client.update_function_code(
        FunctionName=name,
        Publish=True,
        RevisionId=configuration["RevisionId"],
        **code,
    )["Version"]
    waiter_config = {"Delay": 2, "MaxAttempts": 300}
    lambda_client.get_waiter("function_updated_v2").wait(
        FunctionName=name, WaiterConfig=waiter_config
    )
    lambda_client.get_waiter("function_active_v2").wait(
        FunctionName=name, Qualifier=version, WaiterConfig=waiter_config
    )
    lambda_client.update_alias(
        FunctionName=name,
        Name="live",
        FunctionVersion=version,
        RevisionId=alias["RevisionId"],
    )
    print(f"Deployed {name}:live -> {version}")


def deploy_jar(name, path):
    deploy_function(name, {"ZipFile": path.read_bytes()})


def deploy_image(workspace_root, name, image, outputs):
    image_uri = push_image(workspace_root, image, outputs)
    deploy_function(name, {"ImageUri": image_uri})


def deploy_site(site, directory):
    if not (directory / "index.html").is_file():
        raise ValueError(f"Missing index.html in {directory}")
    session = boto3.session.Session()
    s3_client = session.client("s3", region_name="ap-southeast-2")
    cloudfront_client = session.client("cloudfront")
    distributions = [
        distribution["Id"]
        for page in cloudfront_client.get_paginator("list_distributions").paginate()
        for distribution in page["DistributionList"].get("Items", [])
        if site["domain"] in distribution["Aliases"].get("Items", [])
    ]
    if len(distributions) != 1:
        raise ValueError(f"Expected one CloudFront distribution for {site['domain']}")

    files = sorted(
        (path for path in directory.rglob("*") if path.is_file()),
        key=lambda path: (
            path == directory / "index.html",
            path.relative_to(directory),
        ),
    )
    for path in files:
        key = path.relative_to(directory).as_posix()
        s3_client.upload_file(
            str(path),
            site["bucket"],
            key,
            ExtraArgs={
                "ContentType": mimetypes.guess_type(key)[0]
                or "application/octet-stream",
                "CacheControl": "no-cache",
            },
        )
    cloudfront_client.create_invalidation(
        DistributionId=distributions[0],
        InvalidationBatch={
            "Paths": {"Quantity": 1, "Items": ["/*"]},
            "CallerReference": str(uuid.uuid4()),
        },
    )
    print(f"Deployed https://{site['domain']}")


def main():
    parser = argparse.ArgumentParser(
        description="Deploy Lambda code and static websites"
    )
    parser.add_argument("workspace_file", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument(
        "--path",
        action="append",
        dest="paths",
        help="Limit to a manifest root path (e.g. auth_api/infra); repeatable.",
    )
    args = parser.parse_args()

    workspace_root = args.workspace_file.resolve().parent
    roots = json.loads(args.manifest.read_text())["terraform_roots"]
    if args.paths:
        unknown = set(args.paths) - {root["path"] for root in roots}
        if unknown:
            raise ValueError(f"Paths not found in manifest: {sorted(unknown)}")
        roots = [root for root in roots if root["path"] in args.paths]
    outputs = build_artifacts(workspace_root, roots)
    executor = ThreadPoolExecutor(max_workers=10)
    futures = []
    try:
        for root in roots:
            application_id = Path(root["path"]).parts[0]
            for name, label in root["artifacts"].items():
                futures.append(
                    executor.submit(
                        deploy_jar, f"{application_id}_{name}", outputs[label]
                    )
                )
            for name, image in root.get("images", {}).items():
                futures.append(
                    executor.submit(
                        deploy_image,
                        workspace_root,
                        f"{application_id}_{name}",
                        image,
                        outputs,
                    )
                )
            if "site" in root:
                site = root["site"]
                futures.append(
                    executor.submit(deploy_site, site, outputs[site["build"]])
                )
        for future in as_completed(futures):
            future.result()
    finally:
        executor.shutdown(wait=True, cancel_futures=True)


if __name__ == "__main__":
    main()
