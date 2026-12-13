"""Scan worker Lambda image assembly."""

load("@rules_oci//oci:defs.bzl", "oci_image", "oci_load")
load("@rules_pkg//:pkg.bzl", "pkg_tar")
load("@rules_pkg//pkg:mappings.bzl", "pkg_attributes", "pkg_files", "strip_prefix")
load("//third_party/collectorvision:defs.bzl", "collectorvision_cache")
load(
    "//third_party/collectorvision:pins.bzl",
    "CATALOGS",
    "COLLECTORVISION_COMMIT",
    "COLLECTORVISION_SOURCE_URL",
    "MILO_SHA256",
    "MILO_SIZE",
)

def _wheel_files_impl(ctx):
    files = [
        file
        for file in ctx.attr.src[DefaultInfo].files.to_list()
        if file.path.startswith(file.owner.workspace_root + "/site-packages/")
    ]
    return [DefaultInfo(files = depset(files))]

_wheel_files = rule(
    implementation = _wheel_files_impl,
    attrs = {"src": attr.label(mandatory = True)},
)

def _python_dependencies(name):
    wheels = []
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
        package_name = name + "-" + package.replace("_", "-")

        # collectorvision builds a pure python wheel from the pinned source archive.
        wheel_repository = "pypi" if package == "collectorvision" else "pypi_linux_x86_64"
        _wheel_files(
            name = package_name,
            src = "@{}//{}:extracted_whl_files".format(wheel_repository, package),
        )
        wheels.append(":" + package_name)

    pkg_files(
        name = name + "-files",
        srcs = wheels,
        attributes = pkg_attributes(mode = "0555"),
        prefix = "var/task",
        strip_prefix = strip_prefix.from_root("site-packages"),
    )

    pkg_tar(
        name = name,
        srcs = [":" + name + "-files"],
        package_dir = "/",
    )

def scan_worker_image(name, base, handler, repo_tag, application_files, catalog_files = {}):
    """Define the scan worker Lambda image and its offline catalogs."""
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

    _python_dependencies(name = dependencies)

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
