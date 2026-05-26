package com.tomirapaccioni.botplatform.botcatalog.application.service;

import com.tomirapaccioni.botplatform.botcatalog.domain.Bot;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotConfig;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotType;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersion;
import com.tomirapaccioni.botplatform.botcatalog.application.port.PlatformEventPublisher;
import com.tomirapaccioni.botplatform.botcatalog.domain.BotVersionStatus;
import com.tomirapaccioni.botplatform.events.EventType;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.AuditClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.OrganizationClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.SubscriptionClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.integration.WebhookClient;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotRepository;
import com.tomirapaccioni.botplatform.botcatalog.infrastructure.persistence.BotVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("BotCatalogApplicationService")
class BotCatalogApplicationServiceTest {

    @Mock
    private BotRepository botRepository;
    @Mock
    private BotVersionRepository botVersionRepository;
    @Mock
    private SubscriptionClient subscriptionClient;
    @Mock
    private AuditClient auditClient;
    @Mock
    private OrganizationClient organizationClient;
    @Mock
    private WebhookClient webhookClient;
    @Mock
    private PermissionService permissionService;
    @Mock
    private PlatformEventPublisher platformEventPublisher;

    @InjectMocks
    private BotCatalogApplicationService service;

    private static final Long USER_ID = 1L;
    private static final Long ORG_ID = 10L;
    private static final String BOT_ID = "my-bot";

    @BeforeEach
    void setUp() {
        when(organizationClient.isConfigured()).thenReturn(false);
        when(subscriptionClient.canCreateBot(anyLong(), anyInt())).thenReturn(true);
        when(botRepository.countByUserId(anyLong())).thenReturn(0L);
    }

    // --- getBotById ---

    @Test
    @DisplayName("getBotById - encontrado retorna Optional con bot")
    void getBotById_found_returnsOptional() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.getBotById(BOT_ID)).contains(bot);
    }

    @Test
    @DisplayName("getBotById - no encontrado retorna empty")
    void getBotById_notFound_returnsEmpty() {
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.empty());

        assertThat(service.getBotById(BOT_ID)).isEmpty();
    }

    @Test
    @DisplayName("getBotById - excepción retorna empty")
    void getBotById_exception_returnsEmpty() {
        when(botRepository.findById(BOT_ID)).thenThrow(new RuntimeException("DB error"));

        assertThat(service.getBotById(BOT_ID)).isEmpty();
    }

    // --- isBotActive ---

    @Test
    @DisplayName("isBotActive - bot activo retorna true")
    void isBotActive_active_returnsTrue() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        bot.setActive(true);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.isBotActive(BOT_ID)).isTrue();
    }

    @Test
    @DisplayName("isBotActive - bot inactivo retorna false")
    void isBotActive_inactive_returnsFalse() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        bot.setActive(false);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.isBotActive(BOT_ID)).isFalse();
    }

    // --- getBotConfig ---

    @Test
    @DisplayName("getBotConfig - con versión publicada retorna config de versión")
    void getBotConfig_withPublishedVersion_returnsVersionConfig() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        bot.setPublishedVersionId(1L);
        BotVersion version = BotVersion.builder().id(1L).botId(BOT_ID).systemPrompt("prompt").model("gpt-4").build();
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botVersionRepository.findByIdAndBotId(1L, BOT_ID)).thenReturn(Optional.of(version));

        Optional<BotConfig> result = service.getBotConfig(BOT_ID);

        assertThat(result).isPresent();
        assertThat(result.get().getSystemPrompt()).isEqualTo("prompt");
        assertThat(result.get().getModel()).isEqualTo("gpt-4");
    }

    @Test
    @DisplayName("getBotConfig - sin versión publicada retorna config del bot")
    void getBotConfig_withoutPublishedVersion_returnsBotConfig() {
        BotConfig config = BotConfig.builder().model("gpt-3").build();
        Bot bot = createBot(BOT_ID, USER_ID, null);
        bot.setConfig(config);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        Optional<BotConfig> result = service.getBotConfig(BOT_ID);

        assertThat(result).isPresent();
        assertThat(result.get().getModel()).isEqualTo("gpt-3");
    }

    @Test
    @DisplayName("getBotConfig - bot sin config retorna default")
    void getBotConfig_botWithNullConfig_returnsDefault() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        bot.setConfig(null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        Optional<BotConfig> result = service.getBotConfig(BOT_ID);

        assertThat(result).isPresent();
        assertThat(result.get()).isNotNull();
    }

    // --- getBotByIdAndUserId ---

    @Test
    @DisplayName("getBotByIdAndUserId - bot personal dueño retorna bot")
    void getBotByIdAndUserId_personalOwner_returnsBot() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.getBotByIdAndUserId(BOT_ID, USER_ID)).contains(bot);
    }

    @Test
    @DisplayName("getBotByIdAndUserId - bot personal otro usuario retorna empty")
    void getBotByIdAndUserId_personalOtherUser_returnsEmpty() {
        Bot bot = createBot(BOT_ID, 999L, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.getBotByIdAndUserId(BOT_ID, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("getBotByIdAndUserId - bot de org con rol retorna bot")
    void getBotByIdAndUserId_orgWithRole_returnsBot() {
        Bot bot = createBot(BOT_ID, 999L, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);

        assertThat(service.getBotByIdAndUserId(BOT_ID, USER_ID)).contains(bot);
    }

    @Test
    @DisplayName("getBotByIdAndUserId - bot de org sin rol retorna empty")
    void getBotByIdAndUserId_orgWithoutRole_returnsEmpty() {
        Bot bot = createBot(BOT_ID, 999L, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(false);

        assertThat(service.getBotByIdAndUserId(BOT_ID, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("getBotByIdAndUserId - excepción retorna empty")
    void getBotByIdAndUserId_exception_returnsEmpty() {
        when(botRepository.findById(BOT_ID)).thenThrow(new RuntimeException("DB error"));

        assertThat(service.getBotByIdAndUserId(BOT_ID, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("getBotsByUserId - excepción retorna vacío")
    void getBotsByUserId_exception_returnsEmpty() {
        when(botRepository.findByUserIdAndOrganizationIdIsNull(USER_ID)).thenThrow(new RuntimeException("DB error"));

        assertThat(service.getBotsByUserId(USER_ID, null)).isEmpty();
    }

    @Test
    @DisplayName("getBotsByUserId - sin org retorna bots personales")
    void getBotsByUserId_noOrg_returnsPersonalBots() {
        List<Bot> bots = List.of(createBot(BOT_ID, USER_ID, null));
        when(botRepository.findByUserIdAndOrganizationIdIsNull(USER_ID)).thenReturn(bots);

        assertThat(service.getBotsByUserId(USER_ID, null)).isEqualTo(bots);
    }

    @Test
    @DisplayName("getBotsByUserId - con org sin permiso retorna vacío")
    void getBotsByUserId_withOrgNoPermission_returnsEmpty() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(false);

        assertThat(service.getBotsByUserId(USER_ID, ORG_ID)).isEmpty();
    }

    @Test
    @DisplayName("getBotsByUserId - con org con permiso retorna bots")
    void getBotsByUserId_withOrgWithPermission_returnsBots() {
        List<Bot> bots = List.of(createBot(BOT_ID, USER_ID, ORG_ID));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);
        when(botRepository.findByOrganizationId(ORG_ID)).thenReturn(bots);

        assertThat(service.getBotsByUserId(USER_ID, ORG_ID)).isEqualTo(bots);
    }

    // --- validateCreateBotRequest ---

    @Test
    @DisplayName("validateCreateBotRequest - botId null lanza IllegalArgumentException")
    void validateCreateBotRequest_nullBotId_throws() {
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateCreateBotRequest", USER_ID, (String) null, (Long) null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El ID del bot es requerido");
    }

    @Test
    @DisplayName("validateCreateBotRequest - botId vacío lanza IllegalArgumentException")
    void validateCreateBotRequest_blankBotId_throws() {
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateCreateBotRequest", USER_ID, "  ", (Long) null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("El ID del bot es requerido");
    }

    @Test
    @DisplayName("validateCreateBotRequest - sin permiso en org lanza SecurityException")
    void validateCreateBotRequest_noOrgPermission_throws() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(false);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateCreateBotRequest", USER_ID, BOT_ID, ORG_ID))
                .isInstanceOf(SecurityException.class)
                .hasMessage("No tienes permiso para crear bots en esta organización");
    }

    @Test
    @DisplayName("validateCreateBotRequest - límite de suscripción lanza IllegalStateException")
    void validateCreateBotRequest_subscriptionLimit_throws() {
        when(botRepository.countByUserId(USER_ID)).thenReturn(2L);
        when(subscriptionClient.canCreateBot(USER_ID, 2)).thenReturn(false);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateCreateBotRequest", USER_ID, BOT_ID, (Long) null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("límite de bots");
    }

    @Test
    @DisplayName("validateCreateBotRequest - usa total de bots del usuario (incluye organización)")
    void validateCreateBotRequest_usesTotalOwnedBots_includingOrganization() {
        when(botRepository.countByUserId(USER_ID)).thenReturn(3L);
        when(subscriptionClient.canCreateBot(USER_ID, 3)).thenReturn(true);
        when(botRepository.existsById(BOT_ID)).thenReturn(false);

        ReflectionTestUtils.invokeMethod(service, "validateCreateBotRequest", USER_ID, BOT_ID, (Long) null);

        verify(subscriptionClient).canCreateBot(USER_ID, 3);
    }

    @Test
    @DisplayName("validateCreateBotRequest - bot ya existe lanza IllegalArgumentException")
    void validateCreateBotRequest_botExists_throws() {
        when(botRepository.countByUserId(USER_ID)).thenReturn(0L);
        when(subscriptionClient.canCreateBot(USER_ID, 0)).thenReturn(true);
        when(botRepository.existsById(BOT_ID)).thenReturn(true);

        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(service, "validateCreateBotRequest", USER_ID, BOT_ID, (Long) null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Ya existe un bot con ID: " + BOT_ID);
    }

    // --- createBotForUser ---

    @Test
    @DisplayName("createBotForUser - personal crea correctamente")
    void createBotForUser_personal_createsSuccessfully() {
        when(botRepository.countByUserId(USER_ID)).thenReturn(0L);
        when(botRepository.existsById(BOT_ID)).thenReturn(false);
        Bot saved = createBot(BOT_ID, USER_ID, null);
        when(botRepository.save(any(Bot.class))).thenReturn(saved);

        Bot result = service.createBotForUser(USER_ID, BOT_ID, "My Bot", BotType.GENERAL,
                "Desc", true, BotConfig.builder().build(), null);

        assertThat(result).isNotNull();
        ArgumentCaptor<Bot> captor = ArgumentCaptor.forClass(Bot.class);
        verify(botRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(BOT_ID);
        assertThat(captor.getValue().getName()).isEqualTo("My Bot");
        assertThat(captor.getValue().getUserId()).isEqualTo(USER_ID);
        assertThat(captor.getValue().getOrganizationId()).isNull();
        verify(auditClient).record(eq(USER_ID), eq("create_bot"), eq("bot"), eq(BOT_ID), eq("My Bot"));
    }

    @Test
    @DisplayName("createBotForUser - config null usa default")
    void createBotForUser_nullConfig_usesDefault() {
        when(botRepository.countByUserId(USER_ID)).thenReturn(0L);
        when(botRepository.existsById(BOT_ID)).thenReturn(false);
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        service.createBotForUser(USER_ID, BOT_ID, "Bot", BotType.GENERAL, null, null, null, null);

        ArgumentCaptor<Bot> captor = ArgumentCaptor.forClass(Bot.class);
        verify(botRepository).save(captor.capture());
        assertThat(captor.getValue().getConfig()).isNotNull();
        assertThat(captor.getValue().getActive()).isTrue();
    }

    @Test
    @DisplayName("createBotForUser - con organización crea en org")
    void createBotForUser_withOrganization_createsInOrg() {
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(true);
        when(botRepository.countByUserId(USER_ID)).thenReturn(0L);
        when(botRepository.existsById(BOT_ID)).thenReturn(false);
        Bot saved = createBot(BOT_ID, USER_ID, ORG_ID);
        when(botRepository.save(any(Bot.class))).thenReturn(saved);

        Bot result = service.createBotForUser(USER_ID, BOT_ID, "Org Bot", BotType.GENERAL, null, true, BotConfig.builder().build(), ORG_ID);

        assertThat(result).isNotNull();
        ArgumentCaptor<Bot> captor = ArgumentCaptor.forClass(Bot.class);
        verify(botRepository).save(captor.capture());
        assertThat(captor.getValue().getOrganizationId()).isEqualTo(ORG_ID);
    }

    // --- updateBotForUser ---

    @Test
    @DisplayName("updateBotForUser - sin acceso retorna empty")
    void updateBotForUser_noAccess_returnsEmpty() {
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(createBot(BOT_ID, 999L, null)));

        assertThat(service.updateBotForUser(BOT_ID, USER_ID, "New", null, null, null, null)).isEmpty();
    }

    @Test
    @DisplayName("updateBotForUser - con acceso actualiza")
    void updateBotForUser_withAccess_updates() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        Optional<Bot> result = service.updateBotForUser(BOT_ID, USER_ID, "New Name", null, null, null, null);

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("New Name");
        verify(auditClient).record(eq(USER_ID), eq("update_bot"), eq("bot"), eq(BOT_ID), eq("New Name"));
    }

    @Test
    @DisplayName("updateBotForUser - bot de org sin MEMBER lanza SecurityException (403)")
    void updateBotForUser_orgBotNoMember_throwsSecurityException() {
        Bot bot = createBot(BOT_ID, 999L, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(false);
        when(permissionService.canViewBot(USER_ID, BOT_ID)).thenReturn(true);
        when(permissionService.canEditBot(USER_ID, BOT_ID)).thenReturn(false);

        assertThatThrownBy(() -> service.updateBotForUser(BOT_ID, USER_ID, "New", null, null, null, null))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("No tienes permiso");
    }

    @Test
    @DisplayName("updateBotForUser - bot de org con MEMBER actualiza")
    void updateBotForUser_orgBotWithMember_updates() {
        Bot bot = createBot(BOT_ID, 999L, ORG_ID);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(organizationClient.isConfigured()).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "VIEWER")).thenReturn(true);
        when(organizationClient.hasRoleAtLeast(ORG_ID, USER_ID, "MEMBER")).thenReturn(true);
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        Optional<Bot> result = service.updateBotForUser(BOT_ID, USER_ID, "Updated", null, null, null, null);

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Updated");
    }

    @Test
    @DisplayName("updateBotForUser - actualiza todos los campos")
    void updateBotForUser_updatesAllFields() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        BotConfig newConfig = BotConfig.builder().model("gpt-4").build();
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        Optional<Bot> result = service.updateBotForUser(BOT_ID, USER_ID, "New", BotType.SALES, "Desc", false, newConfig);

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("New");
        assertThat(result.get().getType()).isEqualTo(BotType.SALES);
        assertThat(result.get().getDescription()).isEqualTo("Desc");
        assertThat(result.get().getActive()).isFalse();
        assertThat(result.get().getConfig()).isEqualTo(newConfig);
    }

    // --- deleteBotForUser ---

    @Test
    @DisplayName("deleteBotForUser - con acceso elimina")
    void deleteBotForUser_withAccess_deletes() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        boolean result = service.deleteBotForUser(BOT_ID, USER_ID);

        assertThat(result).isTrue();
        verify(botRepository).deleteById(BOT_ID);
        verify(auditClient).record(eq(USER_ID), eq("delete_bot"), eq("bot"), eq(BOT_ID), isNull());
    }

    @Test
    @DisplayName("deleteBotForUser - sin acceso retorna false")
    void deleteBotForUser_noAccess_returnsFalse() {
        Bot bot = createBot(BOT_ID, 999L, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.deleteBotForUser(BOT_ID, USER_ID)).isFalse();
        verify(botRepository, never()).deleteById(any());
    }

    // --- setBotActiveForUser ---

    @Test
    @DisplayName("setBotActiveForUser - sin acceso retorna empty")
    void setBotActiveForUser_noAccess_returnsEmpty() {
        Bot bot = createBot(BOT_ID, 999L, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));

        assertThat(service.setBotActiveForUser(BOT_ID, USER_ID, true)).isEmpty();
    }

    // --- listVersions ---

    @Test
    @DisplayName("listVersions - sin acceso retorna vacío")
    void listVersions_noAccess_returnsEmpty() {
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(createBot(BOT_ID, 999L, null)));

        assertThat(service.listVersions(BOT_ID, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("listVersions - con acceso retorna versiones")
    void listVersions_withAccess_returnsVersions() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        BotVersion v = BotVersion.builder().id(1L).botId(BOT_ID).versionNumber(1).status(BotVersionStatus.PUBLISHED).build();
        when(botVersionRepository.findByBotIdOrderByVersionNumberDesc(BOT_ID)).thenReturn(List.of(v));

        assertThat(service.listVersions(BOT_ID, USER_ID)).hasSize(1).first().extracting(BotVersion::getVersionNumber).isEqualTo(1);
    }

    // --- setPublishedVersion ---

    @Test
    @DisplayName("setPublishedVersion - versión no existe retorna false")
    void setPublishedVersion_versionNotFound_returnsFalse() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botVersionRepository.findByIdAndBotId(999L, BOT_ID)).thenReturn(Optional.empty());

        assertThat(service.setPublishedVersion(BOT_ID, 999L, USER_ID)).isFalse();
    }

    @Test
    @DisplayName("setPublishedVersion - con acceso actualiza")
    void setPublishedVersion_withAccess_updates() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        BotVersion version = BotVersion.builder().id(1L).botId(BOT_ID).versionNumber(1).build();
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botVersionRepository.findByIdAndBotId(1L, BOT_ID)).thenReturn(Optional.of(version));
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        assertThat(service.setPublishedVersion(BOT_ID, 1L, USER_ID)).isTrue();
        verify(webhookClient).dispatch(eq(USER_ID), eq("bot_version_rollback"), anyMap());
    }

    // --- publish ---

    @Test
    @DisplayName("publish - sin acceso retorna empty")
    void publish_noAccess_returnsEmpty() {
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(createBot(BOT_ID, 999L, null)));

        assertThat(service.publish(BOT_ID, USER_ID)).isEmpty();
    }

    @Test
    @DisplayName("publish - con acceso crea versión")
    void publish_withAccess_createsVersion() {
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botVersionRepository.findByBotIdOrderByVersionNumberDesc(BOT_ID)).thenReturn(List.of());
        BotVersion version = BotVersion.builder().id(1L).botId(BOT_ID).versionNumber(1).status(BotVersionStatus.PUBLISHED).build();
        when(botVersionRepository.save(any(BotVersion.class))).thenReturn(version);
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        Optional<BotVersion> result = service.publish(BOT_ID, USER_ID);

        assertThat(result).isPresent();
        assertThat(result.get().getVersionNumber()).isEqualTo(1);
        verify(webhookClient).dispatch(eq(USER_ID), eq("bot_published"), anyMap());
        verify(platformEventPublisher).publish(eq(EventType.BOT_PUBLISHED), eq(USER_ID), argThat(m -> BOT_ID.equals(m.get("botId")) && Integer.valueOf(1).equals(m.get("versionNumber"))));
    }

    @Test
    @DisplayName("publish - con RabbitMQ activo no llama webhookClient y sí publica evento")
    void publish_withRabbitEnabled_publishesEventOnly() {
        ReflectionTestUtils.setField(service, "eventsRabbitmqEnabled", true);
        Bot bot = createBot(BOT_ID, USER_ID, null);
        when(botRepository.findById(BOT_ID)).thenReturn(Optional.of(bot));
        when(botVersionRepository.findByBotIdOrderByVersionNumberDesc(BOT_ID)).thenReturn(List.of());
        BotVersion version = BotVersion.builder().id(1L).botId(BOT_ID).versionNumber(1).status(BotVersionStatus.PUBLISHED).build();
        when(botVersionRepository.save(any(BotVersion.class))).thenReturn(version);
        when(botRepository.save(any(Bot.class))).thenAnswer(i -> i.getArgument(0));

        Optional<BotVersion> result = service.publish(BOT_ID, USER_ID);

        assertThat(result).isPresent();
        verify(platformEventPublisher).publish(eq(EventType.BOT_PUBLISHED), eq(USER_ID), anyMap());
        verify(webhookClient, never()).dispatch(anyLong(), anyString(), anyMap());
    }

    // --- computeNextVersionNumber ---

    @Test
    @DisplayName("computeNextVersionNumber - sin versiones retorna 1")
    void computeNextVersionNumber_noVersions_returns1() {
        when(botVersionRepository.findByBotIdOrderByVersionNumberDesc(BOT_ID)).thenReturn(List.of());

        int next = ReflectionTestUtils.invokeMethod(service, "computeNextVersionNumber", BOT_ID);

        assertThat(next).isEqualTo(1);
    }

    @Test
    @DisplayName("computeNextVersionNumber - con versiones retorna siguiente")
    void computeNextVersionNumber_withVersions_returnsNext() {
        BotVersion v = BotVersion.builder().versionNumber(5).build();
        when(botVersionRepository.findByBotIdOrderByVersionNumberDesc(BOT_ID)).thenReturn(List.of(v));

        int next = ReflectionTestUtils.invokeMethod(service, "computeNextVersionNumber", BOT_ID);

        assertThat(next).isEqualTo(6);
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
