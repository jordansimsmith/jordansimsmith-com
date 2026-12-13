"""CollectorVision cache metadata and Lambda image assembly."""

load("@rules_oci//oci:defs.bzl", "oci_image", "oci_load")
load("@rules_pkg//:pkg.bzl", "pkg_tar")
load("@rules_pkg//pkg:mappings.bzl", "REMOVE_BASE_DIRECTORY", "pkg_attributes", "pkg_files")
load("@rules_python//python:pip.bzl", "whl_filegroup")
load(
    "//third_party/collectorvision:pins.bzl",
    "CATALOGS",
    "COLLECTORVISION_COMMIT",
    "COLLECTORVISION_SOURCE_URL",
    "EMBEDDING",
    "MILO_SHA256",
    "MILO_SIZE",
)

def _feed_entry(catalog):
    assets = {}
    for asset_name, asset in catalog.assets.items():
        assets[asset_name] = {
            "url": asset.url,
            "size": asset.size,
            "sha256": asset.sha256,
        }
    return {
        "public_name": catalog.public_name,
        "descriptor": catalog.descriptor,
        "current_version": catalog.version,
        "rows": catalog.rows,
        "source_updated_at": catalog.source_updated_at,
        "base": {
            "version": catalog.version,
            "rows": catalog.rows,
            "source_updated_at": catalog.source_updated_at,
            "assets": assets,
        },
        "updates": {},
    }

def _feed():
    return {
        "checked_at": max([catalog.source_updated_at for catalog in CATALOGS.values()]),
        "families": {
            "milo1": {
                "embedding": EMBEDDING,
                "catalogs": {key: _feed_entry(catalog) for key, catalog in CATALOGS.items()},
            },
        },
    }

def _cache_impl(ctx):
    feed = ctx.actions.declare_file(ctx.label.name + "-feed.json")
    cache = ctx.actions.declare_directory(ctx.label.name)
    ctx.actions.write(output = feed, content = json.encode(_feed()))
    args = ctx.actions.args()
    args.add("--feed", feed.path)
    args.add("--output", cache.path)
    inputs = [feed]
    for target, url in ctx.attr.assets.items():
        asset = target[DefaultInfo].files.to_list()[0]
        inputs.append(asset)
        args.add("--asset")
        args.add(url)
        args.add(asset.path)
    ctx.actions.run(
        executable = ctx.attr._installer[DefaultInfo].files_to_run,
        arguments = [args],
        inputs = inputs,
        outputs = [cache],
        mnemonic = "InstallCollectorVisionCatalogs",
    )
    return [DefaultInfo(files = depset([cache]))]

collectorvision_cache = rule(
    implementation = _cache_impl,
    attrs = {
        "assets": attr.label_keyed_string_dict(allow_files = True, mandatory = True),
        "_installer": attr.label(
            default = "//third_party/collectorvision:install-catalogs",
            executable = True,
            cfg = "exec",
        ),
    },
)

def collectorvision_image(name, base, handler, repo_tag, application_files, catalog_files = {}):
    """Define the CollectorVision Lambda image and its minimal offline entrypoint."""
    catalogs = name + "-catalogs"
    cache_layer = name + "-cache"
    model = name + "-model"
    license_layer = name + "-license"
    dependencies = name + "-dependencies"
    application = name + "-application"

    collectorvision_cache(
        name = catalogs,
        assets = {
            "@{}//file".format(asset.repository): asset.url
            for catalog in CATALOGS.values()
            for asset in catalog.assets.values()
        },
    )

    python_package_layers = []
    for package in [
        "boto3",
        "botocore",
        "collectorvision",
        "jmespath",
        "numpy",
        "opencv_python_headless",
        "pillow",
        "onnxruntime",
        "packaging",
        "flatbuffers",
        "coloredlogs",
        "humanfriendly",
        "protobuf",
        "python_dateutil",
        "s3transfer",
        "six",
        "sympy",
        "mpmath",
        "urllib3",
    ]:
        package_layer = name + "-" + package.replace("_", "-") + "-dependencies"

        # collectorvision builds a pure python wheel from the pinned source archive.
        wheel_repository = "pypi" if package == "collectorvision" else "pypi_linux_x86_64"
        whl_filegroup(
            name = package_layer + "-wheel",
            whl = "@{}//{}:whl".format(wheel_repository, package),
        )
        pkg_files(
            name = package_layer + "-files",
            srcs = [":" + package_layer + "-wheel"],
            attributes = pkg_attributes(mode = "0555"),
            prefix = "var/task",
            renames = {":" + package_layer + "-wheel": REMOVE_BASE_DIRECTORY},
        )
        pkg_tar(
            name = package_layer,
            srcs = [":" + package_layer + "-files"],
        )
        python_package_layers.append(":" + package_layer)

    pkg_tar(
        name = dependencies,
        deps = python_package_layers,
        package_dir = "/",
    )

    pkg_tar(
        name = application,
        files = application_files,
        package_dir = "/var/task",
    )

    pkg_tar(
        name = cache_layer,
        srcs = [":" + catalogs],
        files = catalog_files,
        package_dir = "/opt/collectorvision",
        strip_prefix = catalogs,
    )

    pkg_tar(
        name = model,
        files = {
            "@collectorvision_milo//file": "models/{}/model.onnx".format(MILO_SHA256),
        },
        package_dir = "/opt/collectorvision",
    )

    pkg_tar(
        name = license_layer,
        files = {
            "@collectorvision_license//file": "usr/share/licenses/collectorvision/LICENSE",
        },
    )

    oci_image(
        name = name,
        base = base,
        cmd = [handler],
        env = {
            "COLLECTORVISION_CACHE": "/opt/collectorvision",
        },
        labels = {
            "org.opencontainers.image.licenses": "AGPL-3.0-or-later",
            "org.opencontainers.image.revision": COLLECTORVISION_COMMIT,
            "org.opencontainers.image.source": COLLECTORVISION_SOURCE_URL,
            "org.opencontainers.image.version": COLLECTORVISION_COMMIT,
            "org.jordansimsmith.collectorvision.catalog-version": str(CATALOGS["scryfall/mtg"].version),
            "org.jordansimsmith.collectorvision.model-size": str(MILO_SIZE),
            "org.jordansimsmith.collectorvision.model-sha256": MILO_SHA256,
        },
        tars = [
            ":" + dependencies,
            ":" + cache_layer,
            ":" + model,
            ":" + license_layer,
            ":" + application,
        ],
    )

    oci_load(
        name = name + "-load",
        image = ":" + name,
        repo_tags = [repo_tag],
        testonly = True,
    )
