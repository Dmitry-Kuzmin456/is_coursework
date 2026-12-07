#!/usr/bin/env bash
set -euo pipefail

demo_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
backend_dir="$(cd "$demo_dir/.." && pwd)"
cache_dir="${TMPDIR:-/tmp}/remkomstroy-maven-$(id -u)"
port="${REMKOMSTROY_PORT:-18080}"
url="http://127.0.0.1:$port/remkomstroy"

compose() {
    docker compose -f "$demo_dir/compose.yaml" "$@"
}

docker info >/dev/null
docker compose version >/dev/null
if ! command -v curl >/dev/null; then
    printf '%s\n' 'Для проверки готовности Swagger установите curl.' >&2
    exit 1
fi
mkdir -p "$backend_dir/target" "$cache_dir"

printf '%s\n' 'Собираю бэкенд в Docker.'
docker run --rm \
    --user "$(id -u):$(id -g)" \
    --env MAVEN_CONFIG=/maven-cache \
    --volume "$cache_dir:/maven-cache" \
    --volume "$backend_dir:/source:ro" \
    --volume "$backend_dir/target:/artifacts" \
    maven:3.9.9-eclipse-temurin-21 \
    sh -eu -c '
        build_dir=$(mktemp -d)
        cp /source/pom.xml "$build_dir/"
        cp -R /source/src "$build_dir/"
        cd "$build_dir"
        mvn -B -ntp -Duser.home=/maven-cache -Dmaven.repo.local=/maven-cache/repository package
        cp target/remkomstroy.war target/postgresql.jar /artifacts/
    '

compose up -d --wait --wait-timeout 60 db
compose up -d --no-deps --force-recreate app

for ((attempt = 0; attempt < 60; attempt++)); do
    if curl --fail --silent --max-time 2 "$url/swagger.html" >/dev/null &&
        curl --fail --silent --max-time 2 "$url/openapi.json" >/dev/null; then
        printf '\nSwagger UI  %s/swagger.html\n' "$url"
        exit 0
    fi
    sleep 1
done

printf '%s\n' 'Стенд не ответил в отведённое время. Последние сообщения WildFly.' >&2
compose logs --tail 80 app >&2
exit 1
