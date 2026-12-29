package com.ninetyduel.i18n;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ServerMessagesTest {

    @Test
    void exactTextIsTranslated() {
        assertThat(ServerMessages.translate("en", "Şifre hatalı")).isEqualTo("Wrong password");
        assertThat(ServerMessages.translate("de", "Lig bulunamadı")).isEqualTo("Liga nicht gefunden");
    }

    @Test
    void turkishAndUnknownLanguagesKeepTheText() {
        assertThat(ServerMessages.translate("tr", "Şifre hatalı")).isEqualTo("Şifre hatalı");
        assertThat(ServerMessages.translate(null, "Şifre hatalı")).isEqualTo("Şifre hatalı");
        assertThat(ServerMessages.translate("ja", "Şifre hatalı")).isEqualTo("Şifre hatalı");
        assertThat(ServerMessages.translate("en", "Hiç bilinmeyen metin")).isEqualTo("Hiç bilinmeyen metin");
    }

    @Test
    void englishServerTextsGetATurkishVersion() {
        assertThat(ServerMessages.translate("tr", "Email already in use")).isEqualTo("Bu e-posta zaten kullanılıyor");
    }

    @Test
    void templatesKeepTheVariableParts() {
        assertThat(ServerMessages.translate("en", "Yetersiz kredi. Mevcut: 120, gerekli: 300"))
                .isEqualTo("Not enough credits. Available: 120, needed: 300");
        assertThat(ServerMessages.translate("fr", "ali \"Cuma Ligi\" ligine katıldı."))
                .isEqualTo("ali a rejoint « Cuma Ligi ».");
        assertThat(ServerMessages.translate("ru", "Oran değişti (1.8 → 1.65): Galatasaray - Fenerbahçe. Kuponu güncelleyip tekrar gönder."))
                .isEqualTo("Коэффициент изменился (1.8 → 1.65): Galatasaray - Fenerbahçe. Обновите купон и отправьте снова.");
    }

    @Test
    void knownWordsInsideATemplateAreTranslatedToo() {
        String tr = "Ücretsiz üyelikte en fazla 1 özel lig oluşturabilir ya da katılabilirsin. "
                + "Premium ile 10 lige kadar oluşturup katılabilirsin.";
        assertThat(ServerMessages.translate("en", tr)).startsWith("With a free account you can create or join at most 1 private league");
    }

    @Test
    void resetMailIsTranslated() {
        String body = """
                Merhaba ali,

                NinetyDuel şifreni sıfırlamak için kodun:

                    123456

                Kod 15 dakika geçerlidir. Bu isteği sen yapmadıysan bu e-postayı yok sayabilirsin; şifren değişmez.
                """;
        assertThat(ServerMessages.translate("es", body)).startsWith("Hola ali,").contains("    123456");
    }

    @Test
    void languageCodesAreNormalized() {
        assertThat(Languages.normalize("pt-BR")).isEqualTo("pt");
        assertThat(Languages.normalize("EN")).isEqualTo("en");
        assertThat(Languages.normalize("ja")).isNull();
        assertThat(Languages.normalize(" ")).isNull();
    }
}
