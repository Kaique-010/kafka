# Ajuste Kafka — Diagnóstico e Correções

Documento de referência dos problemas identificados na varredura inicial e das correções aplicadas para o projeto rodar corretamente.

---

## Visão Geral

O projeto é um exemplo Spring Boot + Kotlin com:

- **Producer** que publica mensagens no tópico `hello-topic`
- **Consumer** que consome e loga as mensagens
- **Controller REST** (`GET /hello`) que dispara o envio

A infraestrutura roda via Docker Compose (ZooKeeper + Kafka).

---

## Problemas Encontrados

### 1. Container Kafka não iniciava (crítico)

**Sintoma:**

```text
Error: environment variable "KAFKA_PROCESS_ROLES" is not set
```

**Causa:** O `docker-compose.yml` usava `confluentinc/cp-kafka:latest` com configuração de ZooKeeper. A tag `latest` passou a exigir modo **KRaft** (`KAFKA_PROCESS_ROLES`), incompatível com a config antiga.

**Correção aplicada:**

- Fixar imagem em `confluentinc/cp-kafka:7.5.0`
- Fixar ZooKeeper em `confluentinc/cp-zookeeper:7.5.0`
- Configurar listeners corretamente para acesso da aplicação na máquina host

```yaml
KAFKA_LISTENERS: PLAINTEXT://0.0.0.0:29092,PLAINTEXT_HOST://0.0.0.0:9092
KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"
```

**Por que importa:** Sem broker ativo na porta `9092`, a aplicação Spring falha ao conectar no Kafka.

---

### 2. Pacotes inconsistentes (beans não registrados)

**Sintoma:** App sobe, mas endpoint `/hello` retorna 404 e consumer/producer não funcionam.

**Causa:** Arquivos físicos em `com/kafka/`, porém com package `com.exemplo.kafka.*`. O `@SpringBootApplication` em `com.kafka` só faz component scan em `com.kafka` e subpacotes.

| Arquivo | Package antes | Package depois |
|---------|---------------|----------------|
| `HelloProducer.kt` | `com.exemplo.kafka.producer` | `com.kafka.producer` |
| `HelloConsumer.kt` | `com.exemplo.kafka.consumer` | `com.kafka.consumer` |
| `HelloController.kt` | `com.exemplo.kafka.controller` | `com.kafka.controller` |

**Correção aplicada:**

- Alinhar packages para `com.kafka.*`
- Reorganizar arquivos em subpastas (`producer/`, `consumer/`, `controller/`)

---

### 3. WebFlux vs MVC incompatível

**Sintoma:** Mesmo com beans corretos, o endpoint REST não responderia.

**Causa:** `pom.xml` usava `spring-boot-starter-webflux`, mas o controller usava anotações MVC (`@GetMapping`, `@RestController` de servlet).

**Correção aplicada:**

- Substituir `spring-boot-starter-webflux` por `spring-boot-starter-web`
- Remover dependências reativas não utilizadas (`reactor-kotlin-extensions`, `kotlinx-coroutines-reactor`)

**Alternativa não adotada:** Manter WebFlux e reescrever o controller com `RouterFunction` ou retornos reativos (`Mono`/`Flux`).

---

### 4. Configuração Kafka ausente no Spring

**Sintoma:** Conexão instável ou dependência do default implícito.

**Causa:** `application.properties` continha apenas `spring.application.name=kafka`.

**Correção aplicada:**

```properties
spring.kafka.bootstrap-servers=localhost:9092
spring.kafka.consumer.group-id=hello-group
spring.kafka.consumer.auto-offset-reset=earliest
```

---

### 5. Listeners Docker mal configurados (antes da correção)

**Sintoma:** Kafka subia mas a app na máquina host não conectava.

**Causa:** `KAFKA_ADVERTISED_LISTENERS` apontava `PLAINTEXT_HOST://kafka:29092` em vez de `localhost:9092`, e faltava `KAFKA_LISTENERS`.

**Correção:** Incluída na atualização do `docker-compose.yml` (item 1).

---

## Arquivos Alterados

| Arquivo | Alteração |
|---------|-----------|
| `docker-compose.yml` | Versão fixa das imagens + listeners corretos |
| `pom.xml` | WebFlux → Web MVC |
| `application.properties` | Config Kafka |
| `HelloProducer.kt` | Package + pasta `producer/` |
| `HelloConsumer.kt` | Package + pasta `consumer/` |
| `HelloController.kt` | Package + pasta `controller/` |
| `README.md` | Instruções de execução |
| `docs/AJUSTE_KAFKA.md` | Este documento |

---

## Fluxo Principal (após correções)

```mermaid
sequenceDiagram
    participant Cliente
    participant HelloController
    participant HelloProducer
    participant Kafka
    participant HelloConsumer

    Cliente->>HelloController: GET /hello?mensagem=...
    HelloController->>HelloProducer: enviar(mensagem)
    HelloProducer->>Kafka: publish hello-topic
    Kafka->>HelloConsumer: consume hello-topic
    HelloConsumer->>HelloConsumer: println(mensagem)
    HelloController-->>Cliente: "Mensagem enviada: ..."
```

---

## Checklist de Validação

- [ ] `docker compose up -d` — Kafka e ZooKeeper com status **Up**
- [ ] `docker ps` — porta `9092` exposta
- [ ] `.\mvnw.cmd spring-boot:run` — app inicia sem erro de conexão Kafka
- [ ] `curl "http://localhost:8080/hello?mensagem=teste"` — retorna 200
- [ ] Console da app exibe bloco "Mensagem recebida do Kafka"

---

## Troubleshooting Docker

### Conflito de nome de container

**Erro:**

```text
Conflict. The container name "/kafka-zookeeper-1" is already in use
```

**Causa:** Container órfão de execução anterior. O `docker compose down` nem sempre remove containers criados fora do contexto atual do compose.

**Solução:**

```powershell
docker rm -f kafka-kafka-1 kafka-zookeeper-1
docker compose up -d
```

Ou:

```powershell
docker compose down --remove-orphans
docker compose up -d
```

---

## Considerações Futuras

- **Produção:** Não usar `KAFKA_AUTO_CREATE_TOPICS_ENABLE` — criar tópicos explicitamente
- **Observabilidade:** Substituir `println` por logger SLF4J no consumer
- **KRaft:** Se quiser eliminar ZooKeeper, migrar compose para modo KRaft com imagem recente
- **Testes:** Adicionar `@EmbeddedKafka` nos testes de integração

---

## Referências

- [Spring for Apache Kafka](https://docs.spring.io/spring-kafka/reference/)
- [Confluent Platform Docker](https://docs.confluent.io/platform/current/installation/docker/config-reference.html)
- [Kafka Listeners Explained](https://www.confluent.io/blog/kafka-listeners-explained/)
