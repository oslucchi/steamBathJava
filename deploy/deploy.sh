#!/bin/bash
# Builds, tests and installs the application on the Pi.
# Usage: deploy/deploy.sh [user@host]     (JAVA_HOME must point to a JDK 25+)
set -euo pipefail
target=${1:-osvaldo@192.168.200.105}
cd "$(dirname "$0")/.."
name=steamBathJava-0.0.1-SNAPSHOT

mvn -q -B clean package

stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
cp "target/$name.jar" "$stage/steamBathJava.jar"
cp -r "target/$name.lib" "$stage/"
install -m 755 deploy/session.sh "$stage/session.sh"

# Settings (~/.steambath/config.txt) and /opt/steambath/log are left alone
rsync -rlpt --delay-updates "$stage/" "$target:/opt/steambath/"
rsync -rlpt --delete "$stage/$name.lib/" "$target:/opt/steambath/$name.lib/"

# session.sh starts the new version when the running one is terminated
ssh "$target" "pkill -f '[s]teamBathJava.jar' || true"
echo "Deployed to $target"
