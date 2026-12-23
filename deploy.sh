#!/bin/sh
# Run from the production directory. Only the Compose manifest changes on release.
set -eu
umask 077
repository=${1:?Expected Forgejo image repository}
revision=${2:?Expected commit SHA}
printf '%s\n' "$repository" | grep -Eq '^git\.hildebrandligtas\.com/hildebrandapp/shorten-url-app$'
printf '%s\n' "$revision" | grep -Eq '^[a-f0-9]{40}$'
test -s .env || { echo 'Provision .env before the first deployment.' >&2; exit 1; }

exec 9>.deploy.lock
flock -w 300 9
candidate=$(mktemp ./compose.release.XXXXXX)
trap 'unlink "$candidate" 2>/dev/null || true' EXIT
sed -e "s|^    image: \${SHORTEN_IMAGE:.*|    image: $repository:sha-$revision|" \
    -e "s|^    image: \${SHORTEN_API_IMAGE:.*|    image: $repository-api:sha-$revision|" \
    "incoming/$revision/compose.yaml" > "$candidate"

compose_release() {
    docker compose --env-file .env -f "$candidate" "$@"
}

images=$(compose_release config --images)
for image in "$repository" "$repository-api"; do
    printf '%s\n' "$images" | grep -Fxq "$image:sha-$revision"
done
compose_release pull --quiet
if compose_release up -d --no-build --wait --wait-timeout 240; then
    if [ -f compose.yaml ]; then
        cp compose.yaml compose.previous.yaml
    fi
    mv "$candidate" compose.yaml
    echo "Deployed $revision"
else
    echo 'Release failed health checks.' >&2
    if [ -f compose.yaml ]; then
        echo 'Restoring the last healthy release.' >&2
        docker compose -f compose.yaml up -d --no-build --pull never --wait --wait-timeout 240
    fi
    exit 1
fi
