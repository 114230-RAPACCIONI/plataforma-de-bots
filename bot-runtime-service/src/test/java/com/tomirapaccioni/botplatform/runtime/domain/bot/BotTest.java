package com.tomirapaccioni.botplatform.runtime.domain.bot;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Bot")
class BotTest {

    @Test
    @DisplayName("builder con valores por defecto")
    void builder_valoresPorDefecto() {
        Bot bot = Bot.builder()
                .id("bot-1")
                .name("MyBot")
                .build();

        assertThat(bot.getId()).isEqualTo("bot-1");
        assertThat(bot.getName()).isEqualTo("MyBot");
        assertThat(bot.getActive()).isTrue();
    }

    @Test
    @DisplayName("builder con todos los campos")
    void builder_todosLosCampos() {
        BotConfig config = BotConfig.builder().model("gpt-4").build();
        Bot bot = Bot.builder()
                .id("b1")
                .name("Bot")
                .type(BotType.GENERAL)
                .active(false)
                .config(config)
                .description("Test")
                .userId(1L)
                .build();

        assertThat(bot.getType()).isEqualTo(BotType.GENERAL);
        assertThat(bot.getConfig()).isEqualTo(config);
        assertThat(bot.getUserId()).isEqualTo(1L);
    }
}
