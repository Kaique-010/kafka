package com.kafka.consumer

import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Service

@Service
class HelloConsumer {

    @KafkaListener(
        topics = ["hello-topic"],
        groupId = "hello-group"
    )
    fun consumir(mensagem: String) {
        println("================================")
        println("Mensagem recebida do Kafka")
        println(mensagem)
        println("================================")
    }
}
