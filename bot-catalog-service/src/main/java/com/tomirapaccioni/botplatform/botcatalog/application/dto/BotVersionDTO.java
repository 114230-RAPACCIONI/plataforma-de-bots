package com.tomirapaccioni.botplatform.botcatalog.application.dto;

import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersionStatus;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class BotVersionDTO {
    private Long id;
    private String botId;
    private Integer versionNumber;
    private BotVersionStatus status;
    private LocalDateTime createdAt;

    public static BotVersionDTO from(BotVersion v) {
        if (v == null) return null;
        BotVersionDTO dto = new BotVersionDTO();
        dto.setId(v.getId());
        dto.setBotId(v.getBotId());
        dto.setVersionNumber(v.getVersionNumber());
        dto.setStatus(v.getStatus());
        dto.setCreatedAt(v.getCreatedAt());
        return dto;
    }
}
