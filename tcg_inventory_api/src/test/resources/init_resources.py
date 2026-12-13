import boto3
import gzip
import hashlib
import json
import os
import time

region_name = "ap-southeast-2"
endpoint_url = "http://localhost:4566"

iam_client = boto3.client("iam", endpoint_url=endpoint_url, region_name=region_name)
lambda_client = boto3.client(
    "lambda", endpoint_url=endpoint_url, region_name=region_name
)
apigateway_client = boto3.client(
    "apigateway", endpoint_url=endpoint_url, region_name=region_name
)
dynamodb_client = boto3.client(
    "dynamodb", endpoint_url=endpoint_url, region_name=region_name
)
sqs_client = boto3.client("sqs", endpoint_url=endpoint_url, region_name=region_name)
secretsmanager_client = boto3.client(
    "secretsmanager", endpoint_url=endpoint_url, region_name=region_name
)
s3_client = boto3.client("s3", endpoint_url=endpoint_url, region_name=region_name)

s3_client.create_bucket(
    Bucket="api.tcg-inventory.jordansimsmith.com",
    CreateBucketConfiguration={"LocationConstraint": region_name},
)

table_name = "tcg_inventory"
dynamodb_client.create_table(
    TableName=table_name,
    AttributeDefinitions=[
        {"AttributeName": "pk", "AttributeType": "S"},
        {"AttributeName": "sk", "AttributeType": "S"},
        {"AttributeName": "gsi1pk", "AttributeType": "S"},
        {"AttributeName": "gsi1sk", "AttributeType": "S"},
        {"AttributeName": "gsi2pk", "AttributeType": "S"},
        {"AttributeName": "gsi2sk", "AttributeType": "S"},
        {"AttributeName": "gsi3pk", "AttributeType": "S"},
        {"AttributeName": "sequence_number", "AttributeType": "N"},
    ],
    KeySchema=[
        {"AttributeName": "pk", "KeyType": "HASH"},
        {"AttributeName": "sk", "KeyType": "RANGE"},
    ],
    GlobalSecondaryIndexes=[
        {
            "IndexName": "gsi1",
            "KeySchema": [
                {"AttributeName": "gsi1pk", "KeyType": "HASH"},
                {"AttributeName": "gsi1sk", "KeyType": "RANGE"},
            ],
            "Projection": {"ProjectionType": "ALL"},
        },
        {
            "IndexName": "gsi2",
            "KeySchema": [
                {"AttributeName": "gsi2pk", "KeyType": "HASH"},
                {"AttributeName": "gsi2sk", "KeyType": "RANGE"},
            ],
            "Projection": {"ProjectionType": "ALL"},
        },
        {
            "IndexName": "gsi3",
            "KeySchema": [
                {"AttributeName": "gsi3pk", "KeyType": "HASH"},
                {"AttributeName": "sequence_number", "KeyType": "RANGE"},
            ],
            "Projection": {"ProjectionType": "ALL"},
        },
    ],
    BillingMode="PAY_PER_REQUEST",
)
dynamodb_client.get_waiter("table_exists").wait(TableName=table_name)

while True:
    table_desc = dynamodb_client.describe_table(TableName=table_name)
    gsis = table_desc["Table"]["GlobalSecondaryIndexes"]
    if all(gsi["IndexStatus"] == "ACTIVE" for gsi in gsis):
        break
    time.sleep(1)

catalog_snapshot_id = "01HF7YAT000000000000000000"
catalog_snapshot_key = (
    f"catalogs/v2/mtg/snapshots/{catalog_snapshot_id}/snapshot.json.gz"
)
catalog_snapshot = {
    "schema_version": 2,
    "game": "mtg",
    "external_source": "fetchtcg",
    "catalog_source": "fetchtcg",
    "snapshot_id": catalog_snapshot_id,
    "capture_started_at": 1700000000,
    "created_at": 1700000000,
    "source_metadata": {
        "game_id": "mtg",
        "endpoint": "/v1/advanced-search",
        "page_size": 100,
        "page_count": 1,
        "product_count": 4,
        "set_count": 1,
    },
    "capture_progress": {"next_continuation": None, "total_products": 4},
    "sets": [{"set_id": "42", "set_code": "dom", "set_name": "Dominaria"}],
    "products": [
        {
            "external_id": "mtg_168_c_dom_normal",
            "name": "Test Card B",
            "language": "en",
            "set_id": "42",
            "collector_number": "169",
            "available_finishes": ["normal"],
            "fetchtcg_cards": {
                "normal": {"card_id": "mtg_168_c_dom_normal", "set_id": "42"}
            },
            "external_references": {
                "scryfallId": "a1b2c3d4-e5f6-7890-abcd-ef1234567890"
            },
            "alternative_group_ids": ["catalog:name:Test Card B"],
            "images": {"front": None, "back": None},
        },
        {
            "external_id": "mtg_hit_c_dom_normal",
            "name": "Test Hit",
            "language": "en",
            "set_id": "42",
            "collector_number": "1",
            "available_finishes": ["normal"],
            "fetchtcg_cards": {
                "normal": {"card_id": "mtg_hit_c_dom_normal", "set_id": "42"}
            },
            "external_references": {
                "scryfallId": "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"
            },
            "alternative_group_ids": ["catalog:name:Test Hit"],
            "images": {"front": None, "back": None},
        },
        {
            "external_id": "mtg_lightning_bolt_sta_normal",
            "name": "Lightning Bolt",
            "language": "en",
            "set_id": "42",
            "collector_number": "42",
            "available_finishes": ["normal", "foil"],
            "fetchtcg_cards": {
                "normal": {"card_id": "mtg_lightning_bolt_sta_normal", "set_id": "42"},
                "foil": {"card_id": "mtg_lightning_bolt_sta_normal", "set_id": "42"},
            },
            "external_references": {
                "scryfallId": "4eaac4fd-95f5-4f38-b593-0101e79a20f9"
            },
            "alternative_group_ids": ["catalog:name:Lightning Bolt"],
            "images": {"front": None, "back": None},
        },
        {
            "external_id": "mtg_lightning_bolt_2xm_normal",
            "name": "Lightning Bolt (Promo)",
            "language": "en",
            "set_id": "42",
            "collector_number": "117",
            "available_finishes": ["normal", "foil"],
            "fetchtcg_cards": {
                "normal": {"card_id": "mtg_lightning_bolt_2xm_normal", "set_id": "42"},
                "foil": {"card_id": "mtg_lightning_bolt_2xm_normal", "set_id": "42"},
            },
            "external_references": {
                "scryfallId": "c83275d7-0d4e-4e25-b8b8-433e9d2a9290"
            },
            "alternative_group_ids": ["catalog:name:Lightning Bolt"],
            "images": {"front": None, "back": None},
        },
    ],
}
catalog_snapshot_bytes = gzip.compress(json.dumps(catalog_snapshot).encode())
s3_client.put_object(
    Bucket="api.tcg-inventory.jordansimsmith.com",
    Key=catalog_snapshot_key,
    Body=catalog_snapshot_bytes,
    ContentType="application/gzip",
)
dynamodb_client.put_item(
    TableName=table_name,
    Item={
        "pk": {"S": "CATALOG#v2#mtg"},
        "sk": {"S": f"SNAPSHOT#{catalog_snapshot_id}"},
        "game": {"S": "mtg"},
        "schema_version": {"N": "2"},
        "snapshot_id": {"S": catalog_snapshot_id},
        "created_at": {"N": "1700000000"},
        "scheduled_at": {"N": "1700000000"},
        "s3_key": {"S": catalog_snapshot_key},
        "checksum_sha256": {"S": hashlib.sha256(catalog_snapshot_bytes).hexdigest()},
    },
)

queue_configs = {
    "scan_identification": {"name": "tcg_inventory_scan_identification.fifo"},
    "scans": {"name": "tcg_inventory_scans.fifo"},
    "reports": {"name": "tcg_inventory_reports.fifo"},
    "pricing": {"name": "tcg_inventory_pricing.fifo"},
    "publish": {"name": "tcg_inventory_publish.fifo"},
    "orders": {"name": "tcg_inventory_orders.fifo"},
    "imports": {"name": "tcg_inventory_imports.fifo"},
}

queue_urls = {}
queue_arns = {}
for queue_key, config in queue_configs.items():
    attributes = {"FifoQueue": "true", "ContentBasedDeduplication": "false"}
    queue_urls[queue_key] = sqs_client.create_queue(
        QueueName=config["name"], Attributes=attributes
    )["QueueUrl"]
    queue_arns[queue_key] = sqs_client.get_queue_attributes(
        QueueUrl=queue_urls[queue_key], AttributeNames=["QueueArn"]
    )["Attributes"]["QueueArn"]

secretsmanager_client.create_secret(
    Name="tcg_inventory",
    SecretString="{}",
)

api_id = apigateway_client.create_rest_api(
    name="tcg_inventory",
    binaryMediaTypes=["image/jpeg"],
    tags={"_custom_id_": "tcg_inventory"},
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
    RoleName=role_name,
    AssumeRolePolicyDocument=json.dumps(assume_role_policy_document),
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

lambda_environment = {
    "SCRYFALL_BASE_URL": os.environ.get("SCRYFALL_BASE_URL", ""),
    "FETCHTCG_BASE_URL": os.environ.get("FETCHTCG_BASE_URL", ""),
    "FIREBASE_TOKEN_URL": os.environ.get("FIREBASE_TOKEN_URL", ""),
}

lambdas = {
    "api": {
        "handler": "com.jordansimsmith.tcginventory.TcgInventoryApiHandler",
        "zip_file": "tcg-inventory-api-handler_deploy.jar",
    },
    "reports_worker": {
        "handler": "com.jordansimsmith.tcginventory.reports.worker.ReportWorkerHandler",
        "zip_file": "report-worker-handler_deploy.jar",
    },
    "pricing_worker": {
        "handler": "com.jordansimsmith.tcginventory.pricing.worker.PricingWorkerHandler",
        "zip_file": "pricing-worker-handler_deploy.jar",
    },
    "publish_worker": {
        "handler": "com.jordansimsmith.tcginventory.publish.worker.PublishWorkerHandler",
        "zip_file": "publish-worker-handler_deploy.jar",
    },
    "orders_worker": {
        "handler": "com.jordansimsmith.tcginventory.orders.worker.OrdersWorkerHandler",
        "zip_file": "orders-worker-handler_deploy.jar",
    },
    "scans_worker": {
        "handler": "com.jordansimsmith.tcginventory.scans.worker.ScanWorkerHandler",
        "zip_file": "scan-worker-handler_deploy.jar",
    },
    "imports_worker": {
        "handler": "com.jordansimsmith.tcginventory.imports.worker.ImportsWorkerHandler",
        "zip_file": "imports-worker-handler_deploy.jar",
    },
}

root_resources = {
    "catalog": {"path": "catalog"},
    "photos": {"path": "photos"},
    "games": {"path": "games"},
    "fetchtcg": {"path": "fetchtcg"},
    "pricing": {"path": "pricing"},
    "imports": {"path": "imports"},
    "sifts": {"path": "sifts"},
    "scans": {"path": "scans"},
    "publish": {"path": "publish"},
    "reports": {"path": "reports"},
    "skus": {"path": "skus"},
    "orders": {"path": "orders"},
}

child_resources = {
    "catalog_cards": {"parent": "catalog", "path": "cards"},
    "catalog_cardimages": {"parent": "catalog", "path": "cardimages"},
    "fetchtcg_account": {"parent": "fetchtcg", "path": "account"},
    "fetchtcg_credentials": {"parent": "fetchtcg", "path": "credentials"},
    "catalog_card_detail": {"parent": "catalog_cards", "path": "{external_id}"},
    "catalog_card_alternatives": {
        "parent": "catalog_card_detail",
        "path": "alternatives",
    },
    "pricing_reprice": {"parent": "pricing", "path": "reprice"},
    "import_detail": {"parent": "imports", "path": "{import_id}"},
    "sift_detail": {"parent": "sifts", "path": "{sift_id}"},
    "import_confirm": {"parent": "import_detail", "path": "confirm"},
    "import_rows": {"parent": "import_detail", "path": "rows"},
    "import_row_detail": {"parent": "import_rows", "path": "{position}"},
    "import_row_photos": {"parent": "import_row_detail", "path": "photos"},
    "import_row_photo_detail": {"parent": "import_row_photos", "path": "{photo_id}"},
    "scan_detail": {"parent": "scans", "path": "{scan_id}"},
    "scan_identify": {"parent": "scan_detail", "path": "identify"},
    "scan_confirm": {"parent": "scan_detail", "path": "confirm"},
    "scan_rows": {"parent": "scan_detail", "path": "rows"},
    "scan_row_detail": {"parent": "scan_rows", "path": "{scan_position}"},
    "sku_detail": {"parent": "skus", "path": "{sku_id}"},
    "sku_units": {"parent": "sku_detail", "path": "units"},
    "sku_unit_detail": {"parent": "sku_units", "path": "{sequence_number}"},
    "order_settings": {"parent": "orders", "path": "settings"},
    "order_detail": {"parent": "orders", "path": "{order_id}"},
    "order_confirm": {"parent": "order_detail", "path": "confirm"},
}

endpoints = {
    "get_catalog_card": {
        "resource": "catalog_card_detail",
        "method": "GET",
    },
    "find_catalog_alternatives": {
        "resource": "catalog_card_alternatives",
        "method": "GET",
    },
    "find_catalog_cards": {
        "resource": "catalog_cards",
        "method": "GET",
    },
    "find_card_images": {
        "resource": "catalog_cardimages",
        "method": "GET",
    },
    "find_photos": {
        "resource": "photos",
        "method": "GET",
    },
    "get_games": {
        "resource": "games",
        "method": "GET",
    },
    "get_fetchtcg_account": {
        "resource": "fetchtcg_account",
        "method": "GET",
    },
    "update_fetchtcg_credentials": {
        "resource": "fetchtcg_credentials",
        "method": "PUT",
    },
    "get_order_settings": {
        "resource": "order_settings",
        "method": "GET",
    },
    "update_order_settings": {
        "resource": "order_settings",
        "method": "PATCH",
    },
    "get_pricing": {
        "resource": "pricing",
        "method": "GET",
    },
    "update_pricing": {
        "resource": "pricing",
        "method": "PATCH",
    },
    "create_reprice": {
        "resource": "pricing_reprice",
        "method": "POST",
    },
    "get_reprice": {
        "resource": "pricing_reprice",
        "method": "GET",
    },
    "create_import": {
        "resource": "imports",
        "method": "POST",
    },
    "create_sift": {
        "resource": "sifts",
        "method": "POST",
    },
    "find_sifts": {
        "resource": "sifts",
        "method": "GET",
    },
    "get_sift": {
        "resource": "sift_detail",
        "method": "GET",
    },
    "find_imports": {
        "resource": "imports",
        "method": "GET",
    },
    "get_import": {
        "resource": "import_detail",
        "method": "GET",
    },
    "delete_import": {
        "resource": "import_detail",
        "method": "DELETE",
    },
    "create_publish": {
        "resource": "publish",
        "method": "POST",
    },
    "get_publish": {
        "resource": "publish",
        "method": "GET",
    },
    "create_report": {
        "resource": "reports",
        "method": "POST",
    },
    "get_reports": {
        "resource": "reports",
        "method": "GET",
    },
    "confirm_import": {
        "resource": "import_confirm",
        "method": "POST",
    },
    "create_scan": {
        "resource": "scans",
        "method": "POST",
    },
    "find_scans": {
        "resource": "scans",
        "method": "GET",
    },
    "get_scan": {
        "resource": "scan_detail",
        "method": "GET",
    },
    "identify_scan": {
        "resource": "scan_identify",
        "method": "POST",
    },
    "confirm_scan": {
        "resource": "scan_confirm",
        "method": "POST",
    },
    "delete_scan_row": {
        "resource": "scan_row_detail",
        "method": "DELETE",
    },
    "delete_scan": {
        "resource": "scan_detail",
        "method": "DELETE",
    },
    "find_skus": {
        "resource": "skus",
        "method": "GET",
    },
    "get_sku": {
        "resource": "sku_detail",
        "method": "GET",
    },
    "find_units": {
        "resource": "sku_units",
        "method": "GET",
    },
    "remove_unit": {
        "resource": "sku_unit_detail",
        "method": "DELETE",
    },
    "update_unit": {
        "resource": "sku_unit_detail",
        "method": "PUT",
    },
    "find_orders": {
        "resource": "orders",
        "method": "GET",
    },
    "get_order": {
        "resource": "order_detail",
        "method": "GET",
    },
    "confirm_order": {
        "resource": "order_confirm",
        "method": "POST",
    },
    "update_import_row": {
        "resource": "import_row_detail",
        "method": "PUT",
    },
    "delete_import_row": {
        "resource": "import_row_detail",
        "method": "DELETE",
    },
    "create_import_row_photo": {
        "resource": "import_row_photos",
        "method": "POST",
    },
    "delete_import_row_photo": {
        "resource": "import_row_photo_detail",
        "method": "DELETE",
    },
}

for function_name, config in lambdas.items():
    with open(f"/opt/code/localstack/{config['zip_file']}", "rb") as f:
        zip_file_bytes = f.read()
    create_kwargs = {
        "FunctionName": function_name,
        "Runtime": "java21",
        "Role": role_arn,
        "Handler": config["handler"],
        "Code": {"ZipFile": zip_file_bytes},
        "Timeout": 30,
        "MemorySize": 1024,
        "Architectures": ["x86_64"],
        "Environment": {"Variables": lambda_environment},
    }
    lambda_client.create_function(**create_kwargs)

lambda_client.create_event_source_mapping(
    EventSourceArn=queue_arns["reports"],
    FunctionName="reports_worker",
    BatchSize=1,
    MaximumBatchingWindowInSeconds=0,
)

lambda_client.create_event_source_mapping(
    EventSourceArn=queue_arns["pricing"],
    FunctionName="pricing_worker",
    BatchSize=1,
    MaximumBatchingWindowInSeconds=0,
)

lambda_client.create_event_source_mapping(
    EventSourceArn=queue_arns["publish"],
    FunctionName="publish_worker",
    BatchSize=1,
    MaximumBatchingWindowInSeconds=0,
)

lambda_client.create_event_source_mapping(
    EventSourceArn=queue_arns["orders"],
    FunctionName="orders_worker",
    BatchSize=1,
    MaximumBatchingWindowInSeconds=0,
)

lambda_client.create_event_source_mapping(
    EventSourceArn=queue_arns["imports"],
    FunctionName="imports_worker",
    BatchSize=1,
    MaximumBatchingWindowInSeconds=0,
)

lambda_client.create_event_source_mapping(
    EventSourceArn=queue_arns["scans"],
    FunctionName="scans_worker",
    BatchSize=1,
    MaximumBatchingWindowInSeconds=0,
)

resource_ids = {}
for name, config in root_resources.items():
    resource_ids[name] = apigateway_client.create_resource(
        restApiId=api_id, parentId=root_id, pathPart=config["path"]
    )["id"]
for name, config in child_resources.items():
    resource_ids[name] = apigateway_client.create_resource(
        restApiId=api_id,
        parentId=resource_ids[config["parent"]],
        pathPart=config["path"],
    )["id"]

for endpoint_name, endpoint in endpoints.items():
    apigateway_client.put_method(
        restApiId=api_id,
        resourceId=resource_ids[endpoint["resource"]],
        httpMethod=endpoint["method"],
        authorizationType="NONE",
    )
    integration_kwargs = {
        "restApiId": api_id,
        "resourceId": resource_ids[endpoint["resource"]],
        "httpMethod": endpoint["method"],
        "type": "AWS_PROXY",
        "integrationHttpMethod": "POST",
        "uri": (
            f"arn:aws:apigateway:{region_name}:lambda:path/2015-03-31/functions/"
            f"arn:aws:lambda:{region_name}:000000000000:function:api/invocations"
        ),
    }
    if endpoint_name == "create_import_row_photo":
        integration_kwargs["contentHandling"] = "CONVERT_TO_TEXT"
    apigateway_client.put_integration(**integration_kwargs)

for function_name in lambdas:
    lambda_client.get_waiter("function_active_v2").wait(FunctionName=function_name)

apigateway_client.create_deployment(restApiId=api_id, stageName="local")
