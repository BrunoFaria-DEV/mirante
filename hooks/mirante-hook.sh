#!/usr/bin/env bash

payload=$(cat 2>/dev/null)
token=${MIRANTE_TOKEN:-}
if [[ -z $token && -r $HOME/.config/mirante/token ]]; then
    token=$(<"$HOME/.config/mirante/token")
fi

if [[ -n $token && -n $payload ]]; then
    curl -sS -m 3 -X POST -H "Authorization: Bearer $token" \
        -H 'Content-Type: application/json' --data-binary @- \
        "${MIRANTE_URL:-http://127.0.0.1:8090}/api/adaptadores/claude-code/hooks" \
        <<< "$payload" >/dev/null 2>&1 &
fi

exit 0
