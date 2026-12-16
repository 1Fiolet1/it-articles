#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")/.."
project=it-articles-e2e-$$
unset DB_USERNAME DB_PASSWORD
export SERVER_PORT=${LAB3_TEST_PORT:-18083}
compose=(docker compose --env-file .env.example -p "$project")
base="http://127.0.0.1:$SERVER_PORT"

cleanup() {
    local exit_code=$?
    if ((exit_code != 0)); then
        "${compose[@]}" logs --tail 60 app users catalog kafka || true
    fi
    "${compose[@]}" down -v --rmi local || exit_code=1
    exit "$exit_code"
}
trap cleanup EXIT
"${compose[@]}" up --build -d --wait --wait-timeout 120

request() {
    local expected=$1 response status
    shift
    response=$(curl --noproxy '*' -sS --max-time 10 -w $'\n%{http_code}' "$@")
    status=${response##*$'\n'}
    body=${response%$'\n'*}
    if [[ "|$expected|" != *"|$status|"* ]]; then
        printf 'Expected HTTP %s, got %s: %s\n' "$expected" "$status" "$body" >&2
        exit 1
    fi
}

wait_for_tags() {
    local filter=$1 stats
    for ((attempt = 0; attempt < 30; attempt++)); do
        stats=$(curl --noproxy '*' -fsS --max-time 4 "$base/api/tags/popular" || true)
        if [[ -n $stats ]] && jq -e "$filter" <<< "$stats" >/dev/null; then
            return
        fi
        sleep 1
    done
    printf 'Tag statistics did not converge: %s\n' "$stats" >&2
    exit 1
}

stamp=$(date +%s)
alice="alice$stamp"
bob="bob$stamp"
password="lab-check-742!"
for user in "$alice" "$bob"; do
    registration=$(jq -nc --arg user "$user" --arg password "$password" '{username:$user,password:$password}')
    request 201 -H 'Content-Type: application/json' -d "$registration" "$base/api/users/register"
    jq -e --arg user "$user" '.username == $user and (has("passwordHash") | not)' <<< "$body" >/dev/null
done
request 409 -H 'Content-Type: application/json' -d "$registration" "$base/api/users/register"
request 401 -u "$alice:wrong-password" "$base/api/me/articles"
request 200 "$base/api/categories"
category=$(jq -er '.[] | select(.slug=="backend") | .id' <<< "$body")
request 200 "$base/api/tags"
tag1=$(jq -er '.[] | select(.slug=="kotlin") | .id' <<< "$body")
tag2=$(jq -er '.[] | select(.slug=="spring") | .id' <<< "$body")
tag3=$(jq -er '.[] | select(.slug=="postgresql") | .id' <<< "$body")

article=$(jq -nc --argjson category "$category" --argjson tag "$tag1" \
    '{title:"Kotlin e2e article",content:"Article for the full backend scenario",categoryId:$category,tagIds:[$tag]}')
request 201 -u "$alice:$password" -H 'Content-Type: application/json' -d "$article" "$base/api/articles"
article_id=$(jq -er '.id' <<< "$body")
version=$(jq -er '.version' <<< "$body")
jq -e --arg user "$alice" --argjson category "$category" \
    '.author.username == $user and .category.id == $category' <<< "$body" >/dev/null
request 200 "$base/api/articles/$article_id"
jq -e --argjson id "$article_id" '.id == $id' <<< "$body" >/dev/null
request 200 "$base/api/me/articles" -u "$alice:$password"
jq -e --argjson id "$article_id" 'any(.[]; .id == $id)' <<< "$body" >/dev/null
request 200 "$base/api/articles?search=KOTLIN&categoryId=$category&tagIds=$tag1"
jq -e --argjson id "$article_id" 'any(.[]; .id == $id)' <<< "$body" >/dev/null
wait_for_tags "any(.[]; .id == $tag1 and .articleCount == 1)"

update=$(jq -c --argjson version "$version" --argjson tag "$tag2" \
    '. + {title:"Updated Kotlin e2e article", version:$version, tagIds:[$tag]}' <<< "$article")
request 403 -X PUT -u "$bob:$password" -H 'Content-Type: application/json' -d "$update" "$base/api/articles/$article_id"
request 200 -X PUT -u "$alice:$password" -H 'Content-Type: application/json' -d "$update" "$base/api/articles/$article_id"
jq -e --argjson version "$version" '.version > $version' <<< "$body" >/dev/null
request 409 -X PUT -u "$alice:$password" -H 'Content-Type: application/json' -d "$update" "$base/api/articles/$article_id"
wait_for_tags "any(.[]; .id == $tag2 and .articleCount == 1) and all(.[]; .id != $tag1)"

invalid=$(jq -c '.categoryId = 99999' <<< "$article")
request 404 -u "$alice:$password" -H 'Content-Type: application/json' -d "$invalid" "$base/api/articles"
"${compose[@]}" stop catalog
request '503|504' "$base/api/categories"
request '503|504' -u "$alice:$password" -H 'Content-Type: application/json' -d "$article" "$base/api/articles"
"${compose[@]}" up -d --wait --wait-timeout 60 catalog
# Wait for the gRPC channel to reconnect after the catalog service restarts.
curl --noproxy '*' -fsS --max-time 4 --retry 8 --retry-all-errors --retry-delay 1 "$base/api/categories" >/dev/null
request 200 -u "$alice:$password" "$base/api/me/articles"
jq -e 'length == 1' <<< "$body" >/dev/null

"${compose[@]}" stop kafka
queued=$(jq -c --argjson tag "$tag3" '. + {title:"Kafka outage article", tagIds:[$tag]}' <<< "$article")
request 201 -u "$alice:$password" -H 'Content-Type: application/json' -d "$queued" "$base/api/articles"
queued_id=$(jq -er '.id' <<< "$body")
request 200 "$base/api/articles/$queued_id"
pending=$("${compose[@]}" exec -T articles-db sh -c \
    'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Atc "SELECT COUNT(*) FROM article_outbox WHERE sent_at IS NULL"')
((pending >= 1))
"${compose[@]}" up -d --wait --wait-timeout 60 kafka
wait_for_tags "any(.[]; .id == $tag3 and .articleCount == 1)"

echo "E2E passed: publish, edit, filter, authorize, Kafka recovery, and unavailable catalog"
