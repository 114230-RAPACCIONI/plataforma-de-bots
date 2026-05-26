package com.tomirapaccioni.botplatform.botcatalog.domain;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "bots")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Bot {

    @Id
    @Column(name = "id", length = 100)
    private String id;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private BotType type;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Embedded
    private BotConfig config;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "user_id")
    private Long userId;

    /** Si no null, el bot pertenece a la organización (acceso por membresía). Si null, es personal del user_id. */
    @Column(name = "organization_id")
    private Long organizationId;

    /** Versión publicada que usa el runtime. Si null, se usa el config del bot (draft). */
    @Column(name = "published_version_id")
    private Long publishedVersionId;
}
