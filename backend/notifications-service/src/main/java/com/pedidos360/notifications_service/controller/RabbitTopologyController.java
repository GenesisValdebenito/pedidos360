package com.pedidos360.notifications_service.controller;

import com.pedidos360.notifications_service.admin.RabbitAdminService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/rabbitmq")
public class RabbitTopologyController {

    private final RabbitAdminService rabbitAdmin;

    public RabbitTopologyController(RabbitAdminService rabbitAdmin) {
        this.rabbitAdmin = rabbitAdmin;
    }

    @PostMapping("/exchanges")
    @ResponseStatus(HttpStatus.CREATED)
    public void crearExchange(@Valid @RequestBody ExchangeRequest request) {
        rabbitAdmin.crearExchange(request.name(), request.type());
    }

    @DeleteMapping("/exchanges/{name}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarExchange(@PathVariable String name) {
        rabbitAdmin.eliminarExchange(name);
    }

    @PostMapping("/bindings")
    @ResponseStatus(HttpStatus.CREATED)
    public void crearBinding(@Valid @RequestBody BindingRequest request) {
        rabbitAdmin.crearBinding(request.exchange(), request.queue(), request.routingKey());
    }

    public record ExchangeRequest(@NotBlank String name,
                                  @NotNull @Pattern(regexp = "direct|topic") String type) {
    }

    public record BindingRequest(@NotBlank String exchange, @NotBlank String queue,
                                 @NotNull String routingKey) {
    }
}
