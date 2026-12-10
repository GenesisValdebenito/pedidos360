#!/bin/sh
set -eu

case "$PEDIDOS360_RABBITMQ_COOKIE" in
  ''|*[!a-zA-Z0-9]*)
    echo "La cookie de RabbitMQ debe ser alfanumérica." >&2
    exit 1
    ;;
esac

if [ "${#PEDIDOS360_RABBITMQ_COOKIE}" -gt 255 ]; then
  echo "La cookie de RabbitMQ debe tener hasta 255 caracteres." >&2
  exit 1
fi

umask 077
printf '%s' "$PEDIDOS360_RABBITMQ_COOKIE" > /var/lib/rabbitmq/.erlang.cookie
chown rabbitmq:rabbitmq /var/lib/rabbitmq/.erlang.cookie
chmod 600 /var/lib/rabbitmq/.erlang.cookie
unset PEDIDOS360_RABBITMQ_COOKIE

exec docker-entrypoint.sh rabbitmq-server
