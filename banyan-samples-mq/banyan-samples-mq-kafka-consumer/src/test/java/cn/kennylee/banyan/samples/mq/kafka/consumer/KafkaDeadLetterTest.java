package cn.kennylee.banyan.samples.mq.kafka.consumer;

import cn.kennylee.banyan.mq.core.spi.MqConsumerDefinition;
import cn.kennylee.banyan.mq.kafka.spring.KafkaMqBackend;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Kafka 死信测试：消费返回 false 且重试耗尽后，消息进入 {@code <topic>.DLT}。
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootTest(properties = "spring.kafka.consumer.auto-offset-reset=earliest")
@EmbeddedKafka(partitions = 1, topics = {KafkaDeadLetterTest.TOPIC, KafkaDeadLetterTest.DLT})
class KafkaDeadLetterTest {

    /** 消费 topic。 */
    static final String TOPIC = "banyan-sample-kafka-dlt";

    /** 死信 topic：Spring Kafka 默认后缀为 {@code -dlt}。 */
    static final String DLT = TOPIC + "-dlt";

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @Autowired
    private KafkaTemplate<String, String> template;

    @Autowired
    private ConsumerFactory<String, String> consumerFactory;

    /** 消费失败且重试耗尽后，消息被转发到死信 topic。 */
    @Test
    void failedMessageIsPublishedToDeadLetter() {
        // given
        KafkaMqBackend backend = new KafkaMqBackend(template, consumerFactory);
        MqConsumerDefinition definition = MqConsumerDefinition.builder()
                .instance("kafka").topic(TOPIC).group("dlt-group").maxRetryTimes(1).build();
        AtomicInteger attempts = new AtomicInteger();
        backend.registerConsumer(definition, (message, context) -> {
            attempts.incrementAndGet();
            return false;
        });

        // when
        template.send(TOPIC, "bad-message");
        await().atMost(20, TimeUnit.SECONDS).until(() -> attempts.get() > 0);

        // then
        Map<String, Object> props = KafkaTestUtils.consumerProps(
                "dlt-reader-" + System.nanoTime(), "true", embeddedKafka);
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, String> consumer =
                     new DefaultKafkaConsumerFactory<String, String>(props).createConsumer()) {
            TopicPartition partition = new TopicPartition(DLT, 0);
            consumer.assign(List.of(partition));
            consumer.seekToBeginning(List.of(partition));
            await().atMost(30, TimeUnit.SECONDS)
                    .until(() -> consumer.endOffsets(List.of(partition)).getOrDefault(partition, 0L) >= 1);
            ConsumerRecord<String, String> record = pollForRecord(consumer, DLT);
            assertNotNull(record, "死信 topic 未收到消息");
            assertEquals("bad-message", record.value());
        }
    }

    /** 轮询直到拿到指定 topic 的记录。 */
    private static ConsumerRecord<String, String> pollForRecord(
            Consumer<String, String> consumer, String topic) {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < deadline) {
            for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                if (topic.equals(record.topic())) {
                    return record;
                }
            }
        }
        return null;
    }
}
