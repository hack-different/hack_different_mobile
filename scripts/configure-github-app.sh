#!/bin/bash
# Saves Hack Different's GitHub App on its AudienceKit audience, the same as the tenants mutation
# updateAudienceGithubApp (audience_kit_api doc/GITHUB.md), by running one Rails command on the Heroku app.
#
#   scripts/configure-github-app.sh <app-id> <client-id> <private-key.pem> [heroku-app]
#
# heroku-app is audience-kit (production) by default; pass audience-kit-next for next. The client secret is
# read from a hidden prompt, and nothing secret is printed. It answers whether the App is installed on the
# organization; once it is, the Projects tab appears in the apps.
set -euo pipefail

AUDIENCE_ID=2416ce6c-f28a-4460-8b6f-840f3c0027c9
ORGANIZATION=hack-different

app_id=${1:?GitHub App ID (numeric, from the App's General page)}
client_id=${2:?Client ID (from the App's General page)}
key_file=${3:?Path to the private key .pem you generated}
heroku_app=${4:-audience-kit}

[[ $app_id =~ ^[0-9]+$ ]] || { echo "App ID should be a number" >&2; exit 1; }
grep -q "PRIVATE KEY-----" "$key_file" || { echo "$key_file isn't a PEM private key" >&2; exit 1; }
read -r -s -p "Client secret: " client_secret; echo
[[ -n $client_secret ]] || { echo "No client secret given" >&2; exit 1; }

key_b64=$(base64 < "$key_file" | tr -d '\n')

ruby='audience = Audience.find(ENV.fetch("HD_AUDIENCE_ID"))
audience.update!(github_app_id: ENV.fetch("HD_APP_ID"), github_organization: ENV.fetch("HD_ORG"),
                 github_app_private_key: Base64.decode64(ENV.fetch("HD_KEY_B64")),
                 github_client_id: ENV.fetch("HD_CLIENT_ID"), github_client_secret: ENV.fetch("HD_CLIENT_SECRET"))
puts "Saved on #{audience.name}. Sign in with GitHub uses its own app: #{audience.github_sign_in_app.present?}"
puts "Installed on the organization: #{GithubCommunity.for(audience)&.installed? || false}"
puts "Callback URL for the App: #{GithubIdentity.redirect_uri}"'

heroku run --no-tty -a "$heroku_app" \
  --env "HD_AUDIENCE_ID=$AUDIENCE_ID;HD_APP_ID=$app_id;HD_ORG=$ORGANIZATION;HD_CLIENT_ID=$client_id;HD_CLIENT_SECRET=$client_secret;HD_KEY_B64=$key_b64" \
  -- bin/rails runner "$ruby"
