#!/usr/bin/env bash
# Makes the Docker daemon of the CI runner ask Google's cache of Docker Hub (mirror.gcr.io) first.
# Pulls from there do not count for the pull limit of the Docker account, which stopped the CI on
# days with many runs (PR #177). If the cache lacks an image or does not answer, Docker falls back
# to Docker Hub by itself. The digests pinned in the repository still decide what is accepted.
#
# docker run, docker compose, "docker build" and Testcontainers use the daemon. The builder of
# setup-buildx-action has its own setting in ci.yml.
#
# Usage: .github/scripts/docker-mirror.sh [configuration file, default /etc/docker/daemon.json]
set -euo pipefail

mirror="https://mirror.gcr.io"
config="${1:-/etc/docker/daemon.json}"

# Keeps the settings of the runner image; the file may be missing.
current="$(sudo cat "$config" 2>/dev/null || true)"
updated="$(jq --arg mirror "$mirror" '."registry-mirrors" = [$mirror]' <<<"${current:-"{}"}")"
sudo tee "$config" <<<"$updated"

sudo systemctl restart docker
docker info --format '{{range .RegistryConfig.Mirrors}}{{println .}}{{end}}' | grep -F "$mirror"
