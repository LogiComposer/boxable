#!/usr/bin/env bash
# Manual fallback for the "Artifactory Release" GitHub workflow.
# Builds the tagged release on master, shows what will be published, asks you to
# type the version to confirm, then deploys the exact built files to Artifactory.
#
# Usage: scripts/release.sh [--dry-run]
#   --dry-run   run all checks and the build, but do not publish
#
# Needs: git, mvn (3.6.3+), JDK 11+, curl, and a <server> entry in ~/.m2/settings.xml
# whose id matches ARTIFACTORY_SERVER_ID (default zoomdata-artifactory-libs).
set -euo pipefail

ARTIFACT_ID=boxable
GROUP_PATH=com/logi/composer/boxable
ARTIFACTORY_BASE=${ARTIFACTORY_BASE:-https://maven.zoomdata.com/artifactory}
ARTIFACTORY_REPO=${ARTIFACTORY_REPO:-ext}
ARTIFACTORY_SERVER_ID=${ARTIFACTORY_SERVER_ID:-zoomdata-artifactory-libs}
RELEASE_BRANCH=${RELEASE_BRANCH:-master}

DRY_RUN=false
case "${1:-}" in
  "") ;;
  --dry-run) DRY_RUN=true ;;
  -h|--help) sed -n '2,11p' "$0"; exit 0 ;;
  *) echo "Unknown option: $1" >&2; exit 2 ;;
esac

die() { echo "ERROR: $*" >&2; exit 1; }
step() { echo; echo "==> $*"; }

cd "$(git rev-parse --show-toplevel)"

step "Checking git state"
BRANCH=$(git rev-parse --abbrev-ref HEAD)
[ "$BRANCH" = "$RELEASE_BRANCH" ] || die "on '$BRANCH'; releases are cut from '$RELEASE_BRANCH'"
[ -z "$(git status --porcelain)" ] || die "working tree has uncommitted changes"
git fetch --quiet --tags origin "$RELEASE_BRANCH"
[ "$(git rev-parse HEAD)" = "$(git rev-parse "origin/$RELEASE_BRANCH")" ] \
  || die "local $RELEASE_BRANCH differs from origin/$RELEASE_BRANCH; pull or push first"

step "Reading version"
VERSION=$(mvn -B -q help:evaluate -Dexpression=project.version -DforceStdout)
case "$VERSION" in *-SNAPSHOT) die "pom version $VERSION is a SNAPSHOT; set the release version first";; esac
TAG=""
for t in "$VERSION" "v$VERSION"; do
  if git rev-parse -q --verify "refs/tags/$t" >/dev/null; then TAG=$t; break; fi
done
[ -n "$TAG" ] || die "no tag $VERSION (or v$VERSION); create and push it first"
[ "$(git rev-list -n 1 "$TAG")" = "$(git rev-parse HEAD)" ] || die "tag $TAG does not point at HEAD"
echo "Version $VERSION, tag $TAG"

step "Checking Artifactory"
STORAGE_URL="$ARTIFACTORY_BASE/api/storage/$ARTIFACTORY_REPO/$GROUP_PATH/$VERSION"
CODE=$(curl -s -o /dev/null -w '%{http_code}' "$STORAGE_URL")
[ "$CODE" = "404" ] || {
  [ "$CODE" = "200" ] && die "$ARTIFACT_ID $VERSION already exists in $ARTIFACTORY_REPO; bump the version"
  die "unexpected HTTP $CODE from $STORAGE_URL"
}
echo "$VERSION not published yet"

step "Building and testing"
mvn -B -P artifactory-release clean verify

JAR="target/$ARTIFACT_ID-$VERSION.jar"
SOURCES="target/$ARTIFACT_ID-$VERSION-sources.jar"
[ -f "$JAR" ] && [ -f "$SOURCES" ] || die "expected $JAR and $SOURCES after the build"

TARGET_URL="$ARTIFACTORY_BASE/$ARTIFACTORY_REPO/$GROUP_PATH/$VERSION/"
cat <<EOF

------------------------------------------------------------
 Release summary
   Artifact : com.logi.composer:$ARTIFACT_ID:$VERSION
   Commit   : $(git rev-parse HEAD) ($TAG)
   Target   : $TARGET_URL
   Server id: $ARTIFACTORY_SERVER_ID (from ~/.m2/settings.xml)
   Files    :
$(sha256sum "$JAR" "$SOURCES" pom.xml | sed 's/^/     /')
------------------------------------------------------------
EOF

if $DRY_RUN; then
  echo "Dry run: nothing published."
  exit 0
fi

read -r -p "Type the version ($VERSION) to publish, anything else to cancel: " ANSWER
[ "$ANSWER" = "$VERSION" ] || { echo "Cancelled; nothing published."; exit 1; }

step "Deploying"
mvn -B org.apache.maven.plugins:maven-deploy-plugin:3.1.3:deploy-file \
  -Dfile="$JAR" \
  -Dsources="$SOURCES" \
  -DpomFile=pom.xml \
  -DrepositoryId="$ARTIFACTORY_SERVER_ID" \
  -Durl="$ARTIFACTORY_BASE/$ARTIFACTORY_REPO"

step "Verifying"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
for pair in "$JAR:$ARTIFACT_ID-$VERSION.jar" "$SOURCES:$ARTIFACT_ID-$VERSION-sources.jar" "pom.xml:$ARTIFACT_ID-$VERSION.pom"; do
  LOCAL=${pair%%:*}; REMOTE=${pair#*:}
  curl -sfL -o "$TMP/$REMOTE" "$TARGET_URL$REMOTE" || die "missing $TARGET_URL$REMOTE"
  cmp -s "$TMP/$REMOTE" "$LOCAL" || die "$REMOTE in Artifactory differs from the local build"
  echo "ok  $REMOTE"
done
echo
echo "Published $ARTIFACT_ID $VERSION to $TARGET_URL"
