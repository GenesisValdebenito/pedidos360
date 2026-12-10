package com.pedidos360.notifications_service.messaging;

import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

@Component
public class NotificacionConsumer {

    private static final Logger logger = LoggerFactory.getLogger(NotificacionConsumer.class);

    private final JsonMapper json = JsonMapper.builder().build();

    @RabbitListener(queues = RabbitMQConfig.NOTIFICACIONES_QUEUE)
    public void recibir(String mensaje, Channel channel,
                        @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        procesarConAck(channel, deliveryTag, () -> procesar(mensaje));
    }

    @RabbitListener(queues = RabbitMQConfig.SEGUIMIENTO_QUEUE)
    public void registrarSeguimiento(String mensaje, Channel channel,
                                     @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        procesarConAck(channel, deliveryTag, () -> {
            JsonNode evento = leerEvento(mensaje);
            logger.info("[SEGUIMIENTO] Pedido {} en estado {}",
                    evento.path("pedidoId").asString(), evento.path("estado").asString());
        });
    }

    @RabbitListener(queues = RabbitMQConfig.CANCELACIONES_QUEUE)
    public void registrarCancelacion(String mensaje, Channel channel,
                                     @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        procesarConAck(channel, deliveryTag, () -> {
            JsonNode evento = leerEvento(mensaje);
            logger.info("[CANCELACION] Pedido {} cancelado", evento.path("pedidoId").asString());
        });
    }

    @RabbitListener(queues = {RabbitMQConfig.NOTIFICACIONES_DLQ, RabbitMQConfig.SEGUIMIENTO_DLQ,
            RabbitMQConfig.CANCELACIONES_DLQ},
            autoStartup = "${pedidos360.rabbitmq.dlq-logging:true}")
    public void registrarFallo(Message mensaje, Channel channel) throws IOException {
        var propiedades = mensaje.getMessageProperties();
        logger.warn("[DLQ] cola={} routingKey={} historial={}", propiedades.getConsumerQueue(),
                propiedades.getReceivedRoutingKey(), propiedades.getHeaders().get("x-death"));
        channel.basicAck(propiedades.getDeliveryTag(), false);
    }

    protected void procesar(String mensaje) {
        JsonNode evento = leerEvento(mensaje);
        logger.info("[NOTIFICACION] Pedido {} en estado {}",
                evento.path("pedidoId").asString(), evento.path("estado").asString());
    }

    private JsonNode leerEvento(String mensaje) {
        JsonNode evento = json.readTree(mensaje);
        if (evento == null || !evento.isObject() || evento.path("pedidoId").isNull()
                || evento.path("pedidoId").asString("").isBlank()
                || evento.path("estado").asString("").isBlank()) {
            throw new IllegalArgumentException("Se esperaba un evento con pedidoId y estado");
        }
        return evento;
    }

    private void procesarConAck(Channel channel, long deliveryTag, Runnable procesamiento) {
        try {
            procesamiento.run();
        } catch (RuntimeException e) {
            logger.warn("Evento rechazado; se envía a la DLQ: {}", e.getClass().getSimpleName());
            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (IOException ex) {
                logger.error("No fue posible rechazar el mensaje", ex);
            }
            return;
        }

        try {
            channel.basicAck(deliveryTag, false);
        } catch (IOException e) {
            logger.error("No fue posible confirmar el mensaje", e);
        }
    }
}
