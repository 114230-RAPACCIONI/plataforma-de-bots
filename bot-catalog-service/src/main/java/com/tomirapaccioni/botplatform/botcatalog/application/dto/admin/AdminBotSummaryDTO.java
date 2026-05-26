package com.tomirapaccioni.botplatform.botcatalog.application.dto.admin;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdminBotSummaryDTO {

    private String id;
    private String name;
    private String type;
    private Boolean active;
    private Long userId;
    private Long organizationId;
    private Long publishedVersionId;

    public static AdminBotSummaryDTO from(Bot b) {
        return AdminBotSummaryDTO.builder()
                .id(b.getId())
                .name(b.getName())
                .type(b.getType() != null ? b.getType().name() : null)
                .active(b.getActive())
                .userId(b.getUserId())
                .organizationId(b.getOrganizationId())
                .publishedVersionId(b.getPublishedVersionId())
                .build();
    }
}
