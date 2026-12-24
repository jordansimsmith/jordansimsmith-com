import boto3
import json
import os

region_name = "ap-southeast-2"
endpoint_url = "http://localhost:4566"

iam_client = boto3.client("iam", endpoint_url=endpoint_url, region_name=region_name)
lambda_client = boto3.client(
    "lambda", endpoint_url=endpoint_url, region_name=region_name
)
apigateway_client = boto3.client(
    "apigateway", endpoint_url=endpoint_url, region_name=region_name
)
secretsmanager_client = boto3.client(
    "secretsmanager", endpoint_url=endpoint_url, region_name=region_name
)
dynamodb_client = boto3.client(
    "dynamodb", endpoint_url=endpoint_url, region_name=region_name
)

secretsmanager_client.create_secret(
    Name="immersion_tracker_api",
    SecretString=json.dumps(
        {
            "tvdb_api_key": "fake-tvdb-key",
            "tmdb_api_read_access_token": "fake-tmdb-access-token",
            "youtube_api_key": "fake-youtube-key",
            "spotify_client_id": "fake-spotify-client-id",
            "spotify_client_secret": "fake-spotify-client-secret",
        }
    ),
)

table_name = "immersion_tracker"
dynamodb_client.create_table(
    TableName=table_name,
    AttributeDefinitions=[
        {"AttributeName": "pk", "AttributeType": "S"},
        {"AttributeName": "sk", "AttributeType": "S"},
    ],
    KeySchema=[
        {"AttributeName": "pk", "KeyType": "HASH"},
        {"AttributeName": "sk", "KeyType": "RANGE"},
    ],
    BillingMode="PAY_PER_REQUEST",
)
dynamodb_client.get_waiter("table_exists").wait(TableName=table_name)

api_id = apigateway_client.create_rest_api(
    name="immersion_tracker", tags={"_custom_id_": "immersion_tracker"}
)["id"]
root_id = apigateway_client.get_resources(restApiId=api_id)["items"][0]["id"]

role_name = "lambda-execution-role"
policy_name = "lambda-execution-policy"
role_arn = f"arn:aws:iam::000000000000:role/{role_name}"
assume_role_policy_document = {
    "Version": "2012-10-17",
    "Statement": [
        {
            "Effect": "Allow",
            "Principal": {"Service": "lambda.amazonaws.com"},
            "Action": "sts:AssumeRole",
        }
    ],
}
iam_client.create_role(
    RoleName=role_name, AssumeRolePolicyDocument=json.dumps(assume_role_policy_document)
)
policy_document = {
    "Version": "2012-10-17",
    "Statement": [{"Effect": "Allow", "Action": "*", "Resource": "*"}],
}
iam_client.put_role_policy(
    RoleName=role_name,
    PolicyName=policy_name,
    PolicyDocument=json.dumps(policy_document),
)

lambdas = {
    "get_progress_handler": {
        "handler": "com.jordansimsmith.immersiontracker.GetProgressHandler",
        "zip_file": "get-progress-handler_deploy.jar",
        "provider_env_names": [],
    },
    "immersion_tracker_api": {
        "handler": "com.jordansimsmith.immersiontracker.ImmersionTrackerApiHandler",
        "zip_file": "immersion-tracker-api-handler_deploy.jar",
        "provider_env_names": ["IMMERSION_TRACKER_TVDB_BASE_URL"],
    },
    "sync_movies_handler": {
        "handler": "com.jordansimsmith.immersiontracker.SyncMoviesHandler",
        "zip_file": "sync-movies-handler_deploy.jar",
        "provider_env_names": ["IMMERSION_TRACKER_TMDB_BASE_URL"],
    },
    "sync_youtube_handler": {
        "handler": "com.jordansimsmith.immersiontracker.SyncYoutubeHandler",
        "zip_file": "sync-youtube-handler_deploy.jar",
        "provider_env_names": ["IMMERSION_TRACKER_YOUTUBE_BASE_URL"],
    },
    "sync_spotify_handler": {
        "handler": "com.jordansimsmith.immersiontracker.SyncSpotifyHandler",
        "zip_file": "sync-spotify-handler_deploy.jar",
        "provider_env_names": [
            "IMMERSION_TRACKER_SPOTIFY_ACCOUNTS_BASE_URL",
            "IMMERSION_TRACKER_SPOTIFY_API_BASE_URL",
        ],
    },
}

endpoints = {
    "progress": {"method": "GET", "function": "get_progress_handler"},
    "shows": {"method": "GET", "function": "immersion_tracker_api"},
    "show": {"method": "PUT", "function": "immersion_tracker_api"},
    "sync": {"method": "POST", "function": "immersion_tracker_api"},
    "syncmovies": {"method": "POST", "function": "sync_movies_handler"},
    "syncyoutube": {"method": "POST", "function": "sync_youtube_handler"},
    "syncspotify": {"method": "POST", "function": "sync_spotify_handler"},
}

provider_env_values = {
    "IMMERSION_TRACKER_TVDB_BASE_URL": os.getenv("IMMERSION_TRACKER_TVDB_BASE_URL"),
    "IMMERSION_TRACKER_TMDB_BASE_URL": os.getenv("IMMERSION_TRACKER_TMDB_BASE_URL"),
    "IMMERSION_TRACKER_YOUTUBE_BASE_URL": os.getenv(
        "IMMERSION_TRACKER_YOUTUBE_BASE_URL"
    ),
    "IMMERSION_TRACKER_SPOTIFY_ACCOUNTS_BASE_URL": os.getenv(
        "IMMERSION_TRACKER_SPOTIFY_ACCOUNTS_BASE_URL"
    ),
    "IMMERSION_TRACKER_SPOTIFY_API_BASE_URL": os.getenv(
        "IMMERSION_TRACKER_SPOTIFY_API_BASE_URL"
    ),
}

function_arns = {}
for function_name, config in lambdas.items():
    with open(config["zip_file"], "rb") as f:
        zip_file_bytes = f.read()

    lambda_env = {
        env_name: provider_env_values[env_name]
        for env_name in config["provider_env_names"]
        if provider_env_values[env_name]
    }

    create_function_request = dict(
        FunctionName=function_name,
        Runtime="java21",
        Role=role_arn,
        Handler=config["handler"],
        Code={"ZipFile": zip_file_bytes},
        Timeout=60,
        MemorySize=512,
    )
    if lambda_env:
        create_function_request["Environment"] = {"Variables": lambda_env}

    function_arns[function_name] = lambda_client.create_function(
        **create_function_request
    )["FunctionArn"]

for path, endpoint in endpoints.items():
    resource_id = apigateway_client.create_resource(
        restApiId=api_id, parentId=root_id, pathPart=path
    )["id"]
    apigateway_client.put_method(
        restApiId=api_id,
        resourceId=resource_id,
        httpMethod=endpoint["method"],
        authorizationType="NONE",
    )
    apigateway_client.put_integration(
        restApiId=api_id,
        resourceId=resource_id,
        httpMethod=endpoint["method"],
        type="AWS_PROXY",
        integrationHttpMethod="POST",
        uri=f"arn:aws:apigateway:us-east-1:lambda:path/2015-03-31/functions/{function_arns[endpoint['function']]}/invocations",
    )

# wait for all lambda functions to be active
for function_name in lambdas:
    lambda_client.get_waiter("function_active_v2").wait(FunctionName=function_name)

apigateway_client.create_deployment(restApiId=api_id, stageName="local")
