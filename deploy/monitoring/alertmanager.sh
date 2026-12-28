#!/bin/sh
# Writes the settings from .env and starts Alertmanager. Without a Telegram bot, alerts only show on the dashboard.
set -eu
umask 077
config=/alertmanager/config.yml

if [ -n "$TELEGRAM_BOT_TOKEN" ] && [ -n "$TELEGRAM_CHAT_ID" ]; then
    cat > $config <<EOF
receivers:
  - name: people
    telegram_configs:
      - api_url: $TELEGRAM_API
        bot_token: "$TELEGRAM_BOT_TOKEN"
        chat_id: $TELEGRAM_CHAT_ID
        message: |-
          {{ range .Alerts.Firing }}🔴 <b>{{ .Annotations.summary }}</b>
          {{ .Annotations.description }}
          {{ end }}{{ range .Alerts.Resolved }}🟢 Solved: {{ .Annotations.summary }}
          {{ end }}
EOF
else
    echo "receivers: [{ name: people }]" > $config
fi
cat >> $config <<EOF
route:
  receiver: people
  # One message for the same problem in several services.
  group_by: [alertname]
  group_wait: 15s
  group_interval: 1m
  repeat_interval: 12h
EOF
exec alertmanager --config.file=$config --storage.path=/alertmanager
