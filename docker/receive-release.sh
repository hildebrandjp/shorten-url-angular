#!/bin/sh
# Forced SSH command on the VPS hosting Forgejo. Accept only the current main SHA.
set -eu
umask 077
cd /docker/shorten-url-angular
forgejo_git() {
    docker exec -u git forgejo-0hks-forgejo-1 git \
        -C /data/git/repositories/yasexxx/shorten-url-app.git "$@"
}
revision=$(forgejo_git rev-parse refs/heads/main)
test "$revision" = "${SSH_ORIGINAL_COMMAND:-}" || exit 1
mkdir -p "incoming/$revision"
for file in compose.yaml deploy.sh; do
    forgejo_git show "$revision:$file" > "incoming/$revision/$file"
done
export DOCKER_CONFIG="$PWD/.docker"
exec sh "incoming/$revision/deploy.sh" git.hildebrandligtas.com/hildebrandapp/shorten-url-app "$revision"
