#!/usr/bin/env python3

import argparse
import json
from urllib.parse import urlencode
from urllib.request import Request, urlopen

import boto3


PAID_STATES = {"to_pick", "fulfilling", "fulfilled"}
SECRET_ID = "tcg_inventory"
FIREBASE_TOKEN_URL = "https://securetoken.googleapis.com/v1/token?key=AIzaSyD7SVUprLrgU-bc0Oh756v17y5NKZNQBB8"
OFFERS_URL = "https://api.fetchtcg.com/v2/private/market/offers/seller"
PAGE_SIZE = 100
USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36"
    " (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)


def parse_args():
    parser = argparse.ArgumentParser(
        description="Backfill paid delivery orders from FetchTCG deliveryInstructions "
        "using the seller's refresh token in the tcg_inventory Secrets Manager secret."
    )
    parser.add_argument("--user", required=True)
    parser.add_argument("--table-name", default="tcg_inventory")
    parser.add_argument("--region", default="ap-southeast-2")
    parser.add_argument(
        "--execute", action="store_true", help="Write order changes (default: dry run)"
    )
    return parser.parse_args()


def get_bearer_token(client, user):
    secret = client.get_secret_value(SecretId=SECRET_ID)
    credentials = json.loads(secret["SecretString"])
    refresh_token = credentials.get(user)
    if not isinstance(refresh_token, str) or not refresh_token.strip():
        raise ValueError(f"Missing or invalid FetchTCG refresh token for user {user}")

    request = Request(
        FIREBASE_TOKEN_URL,
        data=urlencode(
            {"grant_type": "refresh_token", "refresh_token": refresh_token}
        ).encode(),
        headers={"Content-Type": "application/x-www-form-urlencoded"},
    )
    with urlopen(request, timeout=30) as response:
        result = json.load(response)
    bearer_token = result.get("id_token")
    if not isinstance(bearer_token, str) or not bearer_token.strip():
        raise ValueError("Firebase returned a missing or invalid ID token")
    return bearer_token


def find_orders(client, table, user):
    request = {
        "TableName": table,
        "ConsistentRead": True,
        "KeyConditionExpression": "pk = :user AND begins_with(sk, :order)",
        "ExpressionAttributeValues": {
            ":user": {"S": f"USER#{user}"},
            ":order": {"S": "ORDER#"},
        },
        "ProjectionExpression": "pk, sk, order_id, #status, delivery_mode, delivery_instructions",
        "ExpressionAttributeNames": {"#status": "status"},
    }
    pending = {}
    complete = 0
    while True:
        response = client.query(**request)
        for order in response["Items"]:
            if order["status"]["S"] not in PAID_STATES or order.get(
                "delivery_mode"
            ) != {"S": "DELIVERY"}:
                continue
            order_id = order["order_id"]["S"]
            if order["sk"]["S"] != f"ORDER#{order_id.zfill(20)}":
                raise ValueError(f"Unexpected DynamoDB key for order {order_id}")
            if "delivery_instructions" in order:
                require_address(order_id, order["delivery_instructions"].get("S"))
                complete += 1
            else:
                pending[order_id] = order
        continuation = response.get("LastEvaluatedKey")
        if not continuation:
            return pending, complete
        request["ExclusiveStartKey"] = continuation


def require_address(order_id, address):
    if not isinstance(address, str) or not address.strip():
        raise ValueError(
            f"Missing or invalid delivery instructions for order {order_id}"
        )
    return address


def find_delivery_instructions(bearer_token, order_ids):
    addresses = {}
    page = 0
    while order_ids - addresses.keys():
        query = urlencode({"sort": "NEWEST", "size": PAGE_SIZE, "page": page})
        request = Request(
            f"{OFFERS_URL}?{query}",
            headers={"Accept": "application/json", "User-Agent": USER_AGENT},
        )
        request.add_unredirected_header("Authorization", f"Bearer {bearer_token}")
        with urlopen(request, timeout=30) as response:
            result = json.load(response)
        content = result["content"]
        if (
            result["number"] != page
            or result["size"] != PAGE_SIZE
            or not isinstance(result["last"], bool)
            or not isinstance(content, list)
            or len(content) > PAGE_SIZE
        ):
            raise ValueError(f"Invalid FetchTCG pagination on page {page}")
        for offer in content:
            order_id = str(offer["id"])
            if order_id not in order_ids:
                continue
            if order_id in addresses:
                raise ValueError(f"Multiple FetchTCG offers for order {order_id}")
            if offer.get("deliveryMode") != "DELIVERY":
                raise ValueError(
                    f"FetchTCG offer is not a delivery for order {order_id}"
                )
            addresses[order_id] = require_address(
                order_id, offer.get("deliveryInstructions")
            )
        if result["last"]:
            break
        page += 1

    missing = order_ids - addresses.keys()
    if missing:
        raise ValueError(
            "FetchTCG offers were not found for orders " + ", ".join(sorted(missing))
        )
    return addresses


def backfill_order(client, table, order, address):
    order_id = order["order_id"]["S"]
    key = {field: order[field] for field in ("pk", "sk")}
    value = {"S": address}
    client.update_item(
        TableName=table,
        Key=key,
        UpdateExpression="SET delivery_instructions = :address",
        ConditionExpression=(
            "order_id = :order AND delivery_mode = :delivery AND "
            "#status IN (:to_pick, :fulfilling, :fulfilled) AND "
            "attribute_not_exists(delivery_instructions)"
        ),
        ExpressionAttributeNames={"#status": "status"},
        ExpressionAttributeValues={
            ":address": value,
            ":order": order["order_id"],
            ":delivery": {"S": "DELIVERY"},
            ":to_pick": {"S": "to_pick"},
            ":fulfilling": {"S": "fulfilling"},
            ":fulfilled": {"S": "fulfilled"},
        },
    )
    saved = client.get_item(TableName=table, Key=key, ConsistentRead=True)["Item"]
    if saved.get("delivery_instructions") != value:
        raise RuntimeError(
            f"Delivery instructions readback mismatch for order {order_id}"
        )


def main():
    args = parse_args()
    client = boto3.client("dynamodb", region_name=args.region)
    orders, complete = find_orders(client, args.table_name, args.user)
    print(
        f"{'EXECUTE' if args.execute else 'DRY RUN'}: {complete} already complete, "
        f"{len(orders)} paid delivery orders to backfill for {args.user}",
        flush=True,
    )
    if not orders:
        return

    secrets = boto3.client("secretsmanager", region_name=args.region)
    bearer_token = get_bearer_token(secrets, args.user)
    addresses = find_delivery_instructions(bearer_token, orders.keys())
    for order_id, order in orders.items():
        action = "Backfilling" if args.execute else "Would backfill"
        print(f"{action} delivery instructions for order {order_id}", flush=True)
        if args.execute:
            backfill_order(client, args.table_name, order, addresses[order_id])


if __name__ == "__main__":
    main()
