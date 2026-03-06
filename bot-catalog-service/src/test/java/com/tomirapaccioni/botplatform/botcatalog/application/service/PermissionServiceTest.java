package com.tomirapaccioni.botplatform.botcatalog.application.service;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import com.tomirapaccioni.botplatform.botcatalog.application.service.impl.PermissionServiceImpl;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.OrganizationClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("PermissionService")
class PermissionServiceTest {

    @Mock
    private BotRepository botRepository;
    @Mock
    private OrganizationClient organizationClient;

    private PermissionService permissionService;

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER = 999L;
    private static final Long ORG_ID = 10L;
    private static final String BOT_ID = "my-bot";

    @BeforeEach
    void setUp() {
        permissionService = new PermissionServiceImpl(botRepository, organizationClient);
    }

    @Test
    @DisplayName("canEditBot - bot personal dueño retorna true")
    void canEditBot_personalOwner_returnsTrue() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(permissionService.canEditBot(USER_ID, BOT_ID)).isTrue();
    }

    @Test
    @DisplayName("canEditBot - bot personal otro usuario retorna false")
    void canEditBot_personalOtherUser_returnsFalse() {
        Bot bot = createBot(BOT_ID, OTHER_USER, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(permissionService.canEditBot(USER_ID, BOT_ID)).isFalse();
    }

    @Test
    @DisplayName("canEditBot - bot de org con MEMBER retorna true")
    void canEditBot_orgWithMember_returnsTrue() {
        Bot bot = createBot(BOT_ID, OTHER_USER, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(true);

        assertThat(permissionService.canEditBot(USER_ID, BOT_ID)).isTrue();
    }

    @Test
    @DisplayName("canEditBot - bot de org solo VIEWER retorna false")
    void canEditBot_orgViewerOnly_returnsFalse() {
        Bot bot = createBot(BOT_ID, OTHER_USER, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(false);

        assertThat(permissionService.canEditBot(USER_ID, BOT_ID)).isFalse();
    }

    @Test
    @DisplayName("canEditBot - bot no existe retorna false")
    void canEditBot_botNotFound_returnsFalse() {
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.empty());

        assertThat(permissionService.canEditBot(USER_ID, BOT_ID)).isFalse();
    }

    @Test
    @DisplayName("canViewBot - bot personal dueño retorna true")
    void canViewBot_personalOwner_returnsTrue() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(permissionService.canViewBot(USER_ID, BOT_ID)).isTrue();
    }

    @Test
    @DisplayName("canViewBot - bot personal otro usuario retorna false")
    void canViewBot_personalOtherUser_returnsFalse() {
        Bot bot = createBot(BOT_ID, OTHER_USER, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(permissionService.canViewBot(USER_ID, BOT_ID)).isFalse();
    }

    @Test
    @DisplayName("canViewBot - bot de org con VIEWER retorna true")
    void canViewBot_orgWithViewer_returnsTrue() {
        Bot bot = createBot(BOT_ID, OTHER_USER, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);

        assertThat(permissionService.canViewBot(USER_ID, BOT_ID)).isTrue();
    }

    @Test
    @DisplayName("canViewBot - bot de org sin rol retorna false")
    void canViewBot_orgNoRole_returnsFalse() {
        Bot bot = createBot(BOT_ID, OTHER_USER, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(false);

        assertThat(permissionService.canViewBot(USER_ID, BOT_ID)).isFalse();
    }

    private Bot createBot(String id, Long userId, Long orgId) {
        return Bot.builder()
                .id(id)
                .name("Bot")
                .type(BotType.GENERAL)
                .active(true)
                .userId(userId)
                .organizationId(orgId)
                .build();
    }
}
