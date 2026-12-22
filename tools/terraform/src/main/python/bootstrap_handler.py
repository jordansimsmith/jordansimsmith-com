def lambda_handler(event, context):
    raise RuntimeError("Run bazel run //:deploy before invoking this function")
