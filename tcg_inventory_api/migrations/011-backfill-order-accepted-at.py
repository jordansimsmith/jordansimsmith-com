#!/usr/bin/env python3

import argparse
import json
from datetime import datetime
from math import floor
from urllib.parse import urlencode
from urllib.request import Request, urlopen

import boto3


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
        description="Backfill order accepted_at from FetchTCG acceptedAt using the "
        "seller's refresh token in the tcg_inventory Secrets Manager secret."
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
        "ProjectionExpression": "pk, sk, order_id, accepted_at",
    }
    pending = {}
    complete = 0
    while True:
        response = client.query(**request)
        for order in response["Items"]:
            order_id = order["order_id"]["S"]
            if order["sk"]["S"] != f"ORDER#{order_id.zfill(20)}":
                raise ValueError(f"Unexpected DynamoDB key for order {order_id}")
            if "accepted_at" in order:
                int(order["accepted_at"]["N"])
                complete += 1
            else:
                pending[order_id] = order
        continuation = response.get("LastEvaluatedKey")
        if not continuation:
            return pending, complete
        request["ExclusiveStartKey"] = continuation


def get_accepted_at(order_id, value):
    if not isinstance(value, str) or not value.strip():
        raise ValueError(f"Missing or invalid FetchTCG acceptedAt for order {order_id}")
    try:
        accepted_at = datetime.fromisoformat(value)
        if accepted_at.utcoffset() is None:
            raise ValueError("acceptedAt has no UTC offset")
        return floor(accepted_at.timestamp())
    except ValueError as error:
        raise ValueError(
            f"Invalid FetchTCG acceptedAt for order {order_id}: {value}"
        ) from error


def find_accepted_timestamps(bearer_token, order_ids):
    timestamps = {}
    page = 0
    while order_ids - timestamps.keys():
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
            if order_id in timestamps:
                raise ValueError(f"Multiple FetchTCG offers for order {order_id}")
            timestamps[order_id] = get_accepted_at(order_id, offer.get("acceptedAt"))
        if result["last"]:
            break
        page += 1

    missing = order_ids - timestamps.keys()
    if missing:
        raise ValueError(
            "FetchTCG offers were not found for orders " + ", ".join(sorted(missing))
        )
    return timestamps


def backfill_order(client, table, order, accepted_at):
    order_id = order["order_id"]["S"]
    key = {field: order[field] for field in ("pk", "sk")}
    value = {"N": str(accepted_at)}
    client.update_item(
        TableName=table,
        Key=key,
        UpdateExpression="SET accepted_at = :accepted_at",
        ConditionExpression="order_id = :order AND attribute_not_exists(accepted_at)",
        ExpressionAttributeValues={
            ":accepted_at": value,
            ":order": order["order_id"],
        },
    )
    saved = client.get_item(TableName=table, Key=key, ConsistentRead=True)["Item"]
    if saved.get("accepted_at") != value:
        raise RuntimeError(
            f"Acceptance timestamp readback mismatch for order {order_id}"
        )


def main():
    args = parse_args()
    client = boto3.client("dynamodb", region_name=args.region)
    orders, complete = find_orders(client, args.table_name, args.user)
    print(
        f"{'EXECUTE' if args.execute else 'DRY RUN'}: {complete} already complete, "
        f"{len(orders)} orders to backfill for {args.user}",
        flush=True,
    )
    if not orders:
        return

    secrets = boto3.client("secretsmanager", region_name=args.region)
    bearer_token = get_bearer_token(secrets, args.user)
    timestamps = find_accepted_timestamps(bearer_token, orders.keys())
    for order_id, order in orders.items():
        action = "Backfilling" if args.execute else "Would backfill"
        accepted_at = timestamps[order_id]
        print(f"{action} accepted_at={accepted_at} for order {order_id}", flush=True)
        if args.execute:
            backfill_order(client, args.table_name, order, accepted_at)


if __name__ == "__main__":
    main()
