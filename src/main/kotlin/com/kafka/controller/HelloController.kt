package com.kafka.controller

import com.kafka.producer.HelloProducer
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class HelloController(
    private val producer: HelloProducer
) {

    @GetMapping("/hello")
    fun hello(
        @RequestParam mensagem: String
    ): String {
        producer.enviar(mensagem)
        return "Mensagem enviada: $mensagem"
    }
}
