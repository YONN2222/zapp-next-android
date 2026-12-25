#!/bin/sh
# Asks the server of every live channel once whether its stream is there. Run it after changing channels.json.
cd "$(dirname "$0")/.." || exit 1
failed=0

for url in $(sed -n 's/.*"stream_url": "\(.*\)".*/\1/p' app/src/main/res/raw/channels.json | tr -d "\r"); do
	code=$(curl -s -o /dev/null -m 10 -L -w '%{http_code}' "$url")
	if [ "$code" != 200 ]; then
		echo "$code $url"
		failed=1
	fi
done

exit $failed
