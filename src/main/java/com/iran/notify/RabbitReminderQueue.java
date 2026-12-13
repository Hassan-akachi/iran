package com.iran.notify;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/**
 * The durable queue, on when iran.queue=rabbit (e.g. a free CloudAMQP instance).
 * <p>
 *   scheduler ──▶ exchange "iran.jobs" ──▶ queue "iran.reminders" ──▶ listener → ReminderDelivery
 *                                                 │ (failed 3 times; retry settings in application.yml)
 *                                                 ▼
 *                         exchange "iran.jobs.dlx" ──▶ queue "iran.reminders.dlq"   (inspect / replay)
 * <p>
 * Jobs survive restarts (durable queue + persistent messages), and several API instances can
 * share the work: each message goes to exactly one consumer.
 */
@Component
@ConditionalOnProperty(name = "iran.queue", havingValue = "rabbit")
public class RabbitReminderQueue implements ReminderQueue {

    static final String EXCHANGE = "iran.jobs";
    static final String QUEUE = "iran.reminders";
    static final String DLX = "iran.jobs.dlx";
    static final String DLQ = "iran.reminders.dlq";

    private final RabbitTemplate rabbit;
    private final ReminderDelivery delivery;

    public RabbitReminderQueue(RabbitTemplate rabbit, ReminderDelivery delivery) {
        this.rabbit = rabbit;
        this.delivery = delivery;
    }

    @Override
    public void enqueue(ReminderJob job) {
        rabbit.convertAndSend(EXCHANGE, QUEUE, job);
    }

    /** Throwing makes Spring retry; after the last attempt the message is rejected → dead-letter queue. */
    @RabbitListener(queues = QUEUE)
    public void handle(ReminderJob job) {
        delivery.deliver(job);
    }

    @Configuration
    @ConditionalOnProperty(name = "iran.queue", havingValue = "rabbit")
    static class Topology {

        @Bean
        Declarables reminderTopology() {
            DirectExchange jobs = new DirectExchange(EXCHANGE, true, false);
            DirectExchange dlx = new DirectExchange(DLX, true, false);
            Queue queue = QueueBuilder.durable(QUEUE)
                    .withArgument("x-dead-letter-exchange", DLX)
                    .withArgument("x-dead-letter-routing-key", DLQ)
                    .build();
            Queue dlq = QueueBuilder.durable(DLQ).build();
            return new Declarables(jobs, dlx, queue, dlq,
                    BindingBuilder.bind(queue).to(jobs).with(QUEUE),
                    BindingBuilder.bind(dlq).to(dlx).with(DLQ));
        }

        /** Messages as JSON, readable in the RabbitMQ management UI. */
        @Bean
        MessageConverter jsonMessageConverter() {
            return new Jackson2JsonMessageConverter();
        }
    }
}
