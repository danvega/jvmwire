"""Validate the community forms locally. Use --apply to configure the GitHub repository."""

import argparse
import json
from pathlib import Path
import re
import subprocess

import yaml


REPO = "danvega/jvmwire"
CONFIG = Path(__file__).resolve().parents[1] / ".github"


def gh(*args):
    return subprocess.check_output(["gh", *args], text=True)


def load_labels():
    labels = json.loads((CONFIG / "labels.json").read_text())
    names = {label["name"] for label in labels}
    if len(names) != len(labels):
        raise ValueError("Duplicate label")
    for label in labels:
        if not 0 < len(label["name"]) <= 50 or len(label["description"]) > 100:
            raise ValueError(f"Invalid label length in {label['name']}")
        if not re.fullmatch("[0-9a-fA-F]{6}", label["color"]):
            raise ValueError(f"Invalid color for {label['name']}")
    for path in (CONFIG / "ISSUE_TEMPLATE").glob("*.yml"):
        form = yaml.safe_load(path.read_text())
        missing = set(form.get("labels", [])) - names
        if missing:
            raise ValueError(f"Undefined labels in {path.name}: {missing}")
    return labels


def configure(labels):
    state = json.loads(gh("repo", "view", REPO, "--json", "nameWithOwner,visibility,viewerPermission"))
    if (state["nameWithOwner"], state["visibility"], state["viewerPermission"]) != (REPO, "PUBLIC", "ADMIN"):
        raise SystemExit("Expected admin access to the public JVM Wire repository.")
    gh("repo", "edit", REPO, "--enable-issues", "--enable-discussions",
       "--add-topic", "java", "--add-topic", "jvm", "--add-topic", "spring-boot",
       "--add-topic", "news-aggregator", "--add-topic", "mcp-server")
    gh("api", "--method", "PUT", f"repos/{REPO}/private-vulnerability-reporting")
    current = json.loads(gh("label", "list", "--repo", REPO, "--limit", "150", "--json", "name"))
    names = {item["name"] for item in current}
    for label in labels:
        if label["name"] not in names:
            gh("label", "create", label["name"], "--repo", REPO,
               "--description", label["description"], "--color", label["color"])


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Enable GitHub features and add missing labels")
    args = parser.parse_args()
    labels = load_labels()
    print(f"Validated {len(labels)} labels and issue form references.")
    if args.apply:
        configure(labels)
        print("Repository configured.")
