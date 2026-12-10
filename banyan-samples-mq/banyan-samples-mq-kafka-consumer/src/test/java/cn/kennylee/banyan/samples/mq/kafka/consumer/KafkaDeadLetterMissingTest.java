package cn.kennylee.banyan.samples.mq.kafka.consumer;

import cn.kennylee.banyan.mq.core.spi.MqConsumerDefinition;
import cn.kennylee.banyan.mq.kafka.spring.KafkaMqBackend;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.awaitility.Awaitility.await;

/**
 * Kafka 死信降级测试：死信 topic 不可用时跳过失败消息，不阻塞后续消息。
 *
 * @author kennylee
 * @since 0.1.0
 */
@SpringBootTest(properties = {
        "spring.kafka.consumer.auto-offset-reset=earliest",
        "spring.kafka.producer.properties.max.block.ms=2000"})
@EmbeddedKafka(partitions = 1, topics = KafkaDeadLetterMissingTest.TOPIC,
        brokerProperties = {"auto.create.topics.enable=false"})
class KafkaDeadLetterMissingTest {

    /** 消费 topic；死信 topic {@code <topic>-dlt} 故意不存在。 */
    static final String TOPIC = "banyan-sample-kafka-dlt-missing";

    @Autowired
    private KafkaTemplate<String, String> template;

    @Autowired
    private ConsumerFactory<String, String> consumerFactory;

    /** 死信投递失败时跳过该消息，后续消息继续消费。 */
    @Test
    void skipsMessageWhenDeadLetterCannotBePublished() {
        // given
        KafkaMqBackend backend = new KafkaMqBackend(template, consumerFactory);
        MqConsumerDefinition definition = MqConsumerDefinition.builder()
                .instance("kafka").topic(TOPIC).group("dlt-missing-group").maxRetryTimes(0).build();
        AtomicInteger handled = new AtomicInteger();
        backend.registerConsumer(definition, (message, context) -> {
            if ("bad".equals(message.getBody())) {
                return false;
            }
            handled.incrementAndGet();
            return true;
        });

        // when
        template.send(TOPIC, "bad");
        template.send(TOPIC, "ok");

        // then
        await().atMost(30, TimeUnit.SECONDS).until(() -> handled.get() > 0);
    }
}
