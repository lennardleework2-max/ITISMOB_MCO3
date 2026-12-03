"""Create the demo marketplace and Learn documents using a Google Cloud login."""

import argparse
import json
import re
import shutil
import subprocess
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlencode
from urllib.request import Request, urlopen


def firestore_value(value):
    if isinstance(value, bool):
        return {"booleanValue": value}
    if isinstance(value, int):
        return {"integerValue": str(value)}
    if isinstance(value, float):
        return {"doubleValue": value}
    if isinstance(value, str):
        return {"stringValue": value}
    raise ValueError(f"Unsupported catalog field: {value!r}")


def create_document(project, collection, document_id, fields, token):
    endpoint = (
        f"https://firestore.googleapis.com/v1/projects/{project}/databases/(default)/documents/"
        f"{collection}?{urlencode({'documentId': document_id})}"
    )
    body = {"fields": {key: firestore_value(value) for key, value in fields.items()}}
    request = Request(
        endpoint,
        data=json.dumps(body).encode("utf-8"),
        headers={"Content-Type": "application/json", "Authorization": f"Bearer {token}"},
        method="POST",
    )
    try:
        with urlopen(request, timeout=30):
            return "Created"
    except HTTPError as error:
        if error.code == 409:
            return "Already exists"
        raise RuntimeError(f"{collection}/{document_id}: Firestore returned HTTP {error.code}") from error


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("project_id", help="Firebase project ID shown in Project settings")
    parser.add_argument("--dry-run", action="store_true", help="List the documents without writing to Firestore")
    args = parser.parse_args()
    if not re.fullmatch(r"[a-z][a-z0-9-]*[a-z0-9]", args.project_id):
        parser.error("Enter the Firebase project ID, using lowercase letters, digits and hyphens.")
    catalog = json.loads(Path(__file__).with_name("demo_catalog.json").read_text(encoding="utf-8"))
    token = None
    if not args.dry_run:
        gcloud = shutil.which("gcloud")
        if not gcloud:
            parser.error("Install the Google Cloud CLI and sign in with gcloud auth login.")
        try:
            token = subprocess.check_output([gcloud, "auth", "print-access-token"], text=True).strip()
        except subprocess.CalledProcessError:
            parser.exit(1, "Could not get a Google Cloud access token. Check your gcloud login.\n")
    try:
        for collection, documents in catalog.items():
            for document_id, fields in documents.items():
                result = (
                    "Would create" if args.dry_run
                    else create_document(args.project_id, collection, document_id, fields, token)
                )
                print(f"{result}: {collection}/{document_id}")
    except (RuntimeError, URLError, TimeoutError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
