package com.iran.notify;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

/** A job that failed every retry (in-memory queue mode), kept so it can be inspected and replayed. */
@Entity
@Table(name = "dead_letters")
@Getter
@Setter
@NoArgsConstructor
public class DeadLetter {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "job_type", nullable = false, length = 40)
    private String jobType;

    @Column(nullable = false, length = 4000)
    private String payload;

    @Column(length = 1000)
    private String error;

    @Column(nullable = false)
    private int attempts;
}
