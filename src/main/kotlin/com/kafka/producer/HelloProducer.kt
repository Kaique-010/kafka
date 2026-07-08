package com.kafka.producer

import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Service

@Service
class HelloProducer(
    private val kafkaTemplate: KafkaTemplate<String, String>
) {

    fun enviar(mensagem: String) {
        kafkaTemplate.send("hello-topic", mensagem)
    }
}
