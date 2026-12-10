# RabbitMQ para la defensa de Pedidos360

El Compose del clúster ejecuta dos nodos en una EC2. Cada nodo tiene su
propio volumen y los puertos de aplicación y administración quedan en
loopback. En `orders-service` y `notifications-service`, configura
`RABBITMQ_HOST=localhost` y usa el mismo usuario y contraseña del Compose.

## Inicio en EC2

Desde la raíz del repo, copia `infra/rabbitmq/.env.example` a
`infra/rabbitmq/.env` y completa sus valores. Una cookie puede generarse
con `openssl rand -hex 32`. Conserva el archivo fuera de Git.

Si usas el RabbitMQ del Compose de la raíz, detén ese servicio en una
ventana de prueba con `docker compose stop rabbitmq`. Los dos Compose
comparten puertos y el clúster nuevo usa volúmenes nuevos. El volumen
anterior conserva sus mensajes y configuración.

```bash
docker compose --env-file infra/rabbitmq/.env -f infra/docker-compose.rabbitmq.yml up -d
docker compose --env-file infra/rabbitmq/.env -f infra/docker-compose.rabbitmq.yml exec rabbitmq-1 rabbitmqctl cluster_status
```

Comprueba que `rabbit@rabbitmq-1` y `rabbit@rabbitmq-2` aparezcan en
**Running Nodes**. Al iniciar la versión actualizada de
`notifications-service`, el servicio declara la topología.

## Qué mostrar en la prueba

| Cola | Eventos | DLQ |
|---|---|---|
| `notificaciones.queue` | Creación y cambios de estado por exchange direct | `notificaciones.dlq` |
| `seguimiento.queue` | Despacho y entrega por exchange topic | `seguimiento.dlq` |
| `cancelaciones.queue` | Cancelación por exchange topic | `cancelaciones.dlq` |

Crea un pedido y avánzalo hasta despacho. Crea otro y cancélalo mientras
esté en estado CREADO. Busca los registros NOTIFICACION, SEGUIMIENTO y
CANCELACION en `journalctl -u pedidos360@notifications-service`.

Para probar cada DLQ desde el panel, publica el payload `{}` con
`content_type=text/plain`: primero en el exchange direct con
`pedido.creado`, luego en el topic con `pedido.despachado` y con
`pedido.cancelado`. El servicio rechaza cada mensaje y registra su
llegada a la DLQ. Para mostrar mensajes acumulados en la consola,
arranca el servicio con `RABBITMQ_DLQ_LOGGING=false`. Al activarlo de
nuevo procesa y confirma esos mensajes después de registrarlos.

## Administración desde EC2

El servicio escucha en `127.0.0.1:8086`. Usa nombres de prueba y ejecuta:

```bash
base=http://127.0.0.1:8086/api
curl -fsS -X POST "$base/queues" -H 'Content-Type: application/json' -d '{"name":"eft.demo.queue"}'
curl -fsS -X POST "$base/rabbitmq/exchanges" -H 'Content-Type: application/json' -d '{"name":"eft.demo.topic","type":"topic"}'
curl -fsS -X POST "$base/rabbitmq/bindings" -H 'Content-Type: application/json' -d '{"exchange":"eft.demo.topic","queue":"eft.demo.queue","routingKey":"demo.#"}'
curl -fsS -X DELETE "$base/queues/eft.demo.queue"
curl -fsS -X DELETE "$base/rabbitmq/exchanges/eft.demo.topic"
```
