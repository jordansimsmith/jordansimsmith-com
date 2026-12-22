import argparse
import json
import os
import subprocess
import tempfile
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

import boto3

PLAN_DIR = Path("/tmp")


def parse_args():
    parser = argparse.ArgumentParser(
        description="Apply terraform across manifest-defined infra directories"
    )
    parser.add_argument(
        "workspace_file",
        type=Path,
        help="Path to a file in the workspace root (kept for Bazel run compatibility).",
    )
    parser.add_argument("manifest", type=Path, help="Path to terraform manifest file")
    parser.add_argument(
        "bootstrap_jar", type=Path, help="Path to the shared bootstrap JAR"
    )
    parser.add_argument(
        "bootstrap_image_push",
        type=Path,
        help="Path to the bootstrap image push executable",
    )
    parser.add_argument(
        "--path",
        action="append",
        dest="paths",
        help="Limit to a manifest terraform root path (e.g. auth_api/infra); repeatable.",
    )
    return parser.parse_args()


def load_terraform_roots(workspace_root, manifest_path, paths):
    manifest = json.loads(manifest_path.read_text())
    terraform_roots = []
    for entry in manifest["terraform_roots"]:
        relative_path = Path(entry["path"])
        terraform_roots.append(
            {
                "relative_path": relative_path,
                "infra_dir": workspace_root / relative_path,
                "name": relative_path.parts[0],
                "images": entry.get("images", {}),
            }
        )

    if paths:
        known_paths = {str(root["relative_path"]) for root in terraform_roots}
        unknown_paths = set(paths) - known_paths
        if unknown_paths:
            raise ValueError(
                f"Paths not found in manifest: {sorted(unknown_paths)}. "
                f"Known paths: {sorted(known_paths)}"
            )
        terraform_roots = [
            root for root in terraform_roots if str(root["relative_path"]) in paths
        ]

    return terraform_roots


def push_bootstrap_image(workspace_root, bootstrap_image_push):
    ecr = boto3.client("ecr", region_name="ap-southeast-2")
    repository = ecr.describe_repositories(repositoryNames=["lambda_bootstrap"])[
        "repositories"
    ][0]
    repository_uri = repository["repositoryUri"]
    authorization = ecr.get_authorization_token()["authorizationData"][0]
    registry = repository_uri.split("/", 1)[0]

    temporary_directory = workspace_root / "tmp"
    temporary_directory.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(
        prefix="lambda-bootstrap-", dir=temporary_directory
    ) as docker_config:
        (Path(docker_config) / "config.json").write_text(
            json.dumps(
                {"auths": {registry: {"auth": authorization["authorizationToken"]}}}
            )
        )
        print(f"Publishing bootstrap image to {repository_uri}...")
        subprocess.run(
            [
                str(bootstrap_image_push),
                "--repository",
                repository_uri,
            ],
            cwd=workspace_root,
            env=os.environ | {"DOCKER_CONFIG": docker_config},
            check=True,
        )


def plan_path(terraform_root):
    return PLAN_DIR / f"{terraform_root['name']}.tfplan"


def run_plan(terraform_root, bootstrap_jar):
    try:
        subprocess.run(
            ["terraform", "init", "-input=false"],
            cwd=terraform_root["infra_dir"],
            capture_output=True,
            text=True,
            check=True,
        )
    except subprocess.CalledProcessError as exc:
        return terraform_root, 1, exc.stdout, exc.stderr

    result = subprocess.run(
        [
            "terraform",
            "plan",
            f"-out={plan_path(terraform_root)}",
            "-detailed-exitcode",
            "-input=false",
        ],
        cwd=terraform_root["infra_dir"],
        env=os.environ | {"TF_VAR_bootstrap_jar": str(bootstrap_jar)},
        capture_output=True,
        text=True,
    )
    return terraform_root, result.returncode, result.stdout, result.stderr


def plan_all(terraform_roots, bootstrap_jar):
    print("Planning all directories...")
    with_changes = []
    with ThreadPoolExecutor() as executor:
        futures = {
            executor.submit(run_plan, terraform_root, bootstrap_jar): terraform_root
            for terraform_root in terraform_roots
        }
        for future in as_completed(futures):
            terraform_root, code, _, stderr = future.result()
            if code == 1:
                raise RuntimeError(f"{terraform_root['name']} plan failed:\n{stderr}")
            if code == 2:
                with_changes.append(terraform_root)
                print(f"  {terraform_root['name']}: changes detected")
            elif code == 0:
                print(f"  {terraform_root['name']}: no changes")
            else:
                raise RuntimeError(
                    f"{terraform_root['name']} returned unexpected Terraform plan "
                    f"exit code {code}\n{stderr}"
                )
    return with_changes


def show_plans(terraform_roots):
    print(f"\n{'=' * 60}\nPlanned changes:\n{'=' * 60}")
    for terraform_root in sorted(terraform_roots, key=lambda item: item["name"]):
        result = subprocess.run(
            ["terraform", "show", plan_path(terraform_root)],
            cwd=terraform_root["infra_dir"],
            capture_output=True,
            text=True,
            check=True,
        )
        print(f"\n--- {terraform_root['name']} ---\n{result.stdout}")


def apply_changes(terraform_roots):
    for terraform_root in sorted(terraform_roots, key=lambda item: item["name"]):
        print(f"\nApplying: {terraform_root['name']}")
        subprocess.run(
            ["terraform", "apply", "-parallelism=5", plan_path(terraform_root)],
            cwd=terraform_root["infra_dir"],
            check=True,
        )


def main():
    args = parse_args()
    workspace_root = args.workspace_file.resolve().parent
    terraform_roots = load_terraform_roots(workspace_root, args.manifest, args.paths)
    print(
        f"Loaded {len(terraform_roots)} Terraform roots from manifest {args.manifest}"
    )

    try:
        if any(terraform_root["images"] for terraform_root in terraform_roots):
            push_bootstrap_image(workspace_root, args.bootstrap_image_push.absolute())
        with_changes = plan_all(terraform_roots, args.bootstrap_jar.resolve())
        if not with_changes:
            print("\nNo changes to apply.")
            return

        show_plans(with_changes)
        if input("\nApply these changes? Type 'yes' to confirm: ") != "yes":
            print("Aborted.")
            return
        apply_changes(with_changes)
    finally:
        for terraform_root in terraform_roots:
            plan_path(terraform_root).unlink(missing_ok=True)


if __name__ == "__main__":
    main()
