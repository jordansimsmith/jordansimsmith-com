#!/usr/bin/env python3

import argparse

import boto3


TABLE = "tcg_inventory"
REGION = "ap-southeast-2"
EXTERNAL_ID = "ea1072d6-afda-4282-8dff-06a76ceb447d"
SKU_ID = f"mtg#scryfall#{EXTERNAL_ID}#normal#NM"
PREVIOUS_FETCH_CARD_ID = "mtg_214_r_thb_normal"
FETCH_CARD_ID = "mtg_336_r_thb_normal"
FETCH_SET_ID = "3287"


def parse_args():
    parser = argparse.ArgumentParser(
        description="Correct the saved FetchTCG mapping for Dream Trawler THB #336."
    )
    parser.add_argument("--user", required=True)
    parser.add_argument("--table-name", default=TABLE)
    parser.add_argument("--region", default=REGION)
    parser.add_argument(
        "--execute", action="store_true", help="Write changes (default: dry run)"
    )
    return parser.parse_args()


def get_sku(client, table, user):
    key = {
        "pk": {"S": f"USER#{user}#SKU#{SKU_ID}"},
        "sk": {"S": "SKU"},
    }
    item = client.get_item(TableName=table, Key=key, ConsistentRead=True).get("Item")
    if item is None:
        raise ValueError(f"Inventory SKU was not found for user {user}")

    expected = {
        "game": {"S": "mtg"},
        "external_id": {"S": EXTERNAL_ID},
        "name": {"S": "Dream Trawler"},
        "set_name": {"S": "Theros Beyond Death"},
        "collector_number": {"S": "336"},
        "finish": {"S": "normal"},
        "condition": {"S": "NM"},
        "fetchtcg_set_id": {"N": FETCH_SET_ID},
    }
    for name, value in expected.items():
        if item.get(name) != value:
            raise ValueError(f"Unexpected {name} on inventory SKU for user {user}")
    return key, item


def update_mapping(client, table, key, user):
    client.update_item(
        TableName=table,
        Key=key,
        UpdateExpression="SET fetchtcg_card_id = :replacement",
        ConditionExpression=(
            "#game = :game AND external_id = :external_id AND #finish = :finish "
            "AND #condition = :condition AND fetchtcg_set_id = :set_id "
            "AND fetchtcg_card_id = :previous"
        ),
        ExpressionAttributeNames={
            "#game": "game",
            "#finish": "finish",
            "#condition": "condition",
        },
        ExpressionAttributeValues={
            ":replacement": {"S": FETCH_CARD_ID},
            ":game": {"S": "mtg"},
            ":external_id": {"S": EXTERNAL_ID},
            ":finish": {"S": "normal"},
            ":condition": {"S": "NM"},
            ":set_id": {"N": FETCH_SET_ID},
            ":previous": {"S": PREVIOUS_FETCH_CARD_ID},
        },
    )
    saved = client.get_item(TableName=table, Key=key, ConsistentRead=True).get("Item")
    if saved is None or saved.get("fetchtcg_card_id") != {"S": FETCH_CARD_ID}:
        raise RuntimeError(f"FetchTCG mapping readback mismatch for user {user}")


def main():
    args = parse_args()
    client = boto3.client("dynamodb", region_name=args.region)
    key, item = get_sku(client, args.table_name, args.user)
    current = item.get("fetchtcg_card_id")
    label = f"{args.user} / {SKU_ID}"
    if current == {"S": FETCH_CARD_ID}:
        print(f"Already corrected: {label}")
        return
    if current != {"S": PREVIOUS_FETCH_CARD_ID}:
        raise ValueError(f"Unexpected FetchTCG card ID on inventory SKU: {label}")

    action = "Updating" if args.execute else "Would update"
    print(f"{action} {label}: {PREVIOUS_FETCH_CARD_ID} -> {FETCH_CARD_ID}")
    if args.execute:
        update_mapping(client, args.table_name, key, args.user)
        print(f"Updated {label}")


if __name__ == "__main__":
    main()
