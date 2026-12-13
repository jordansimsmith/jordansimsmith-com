"""Build the offline cache for pinned CollectorVision catalogs."""

load(":pins.bzl", "CATALOGS", "EMBEDDING")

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
            default = Label(":install-catalogs"),
            executable = True,
            cfg = "exec",
        ),
    },
)
