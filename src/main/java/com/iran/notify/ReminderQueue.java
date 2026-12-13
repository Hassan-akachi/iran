package com.iran.notify;

/**
 * Where reminder jobs wait to be delivered. Two implementations, picked by iran.queue:
 *   memory  (default) a background thread with retries, failures saved to dead_letters
 *   rabbit  RabbitMQ with retries and a dead-letter queue
 * The scheduler doesn't know or care which one runs: that's the point of the interface.
 */
public interface ReminderQueue {

    void enqueue(ReminderJob job);
}
