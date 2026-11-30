package com.ninetyduel.entity;

import com.ninetyduel.enums.DemoPhase;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "demo_round_state")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DemoRoundState {

    @Id
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DemoPhase phase = DemoPhase.BETTING;

    @Column(name = "transition_at")
    private Instant transitionAt;
}
