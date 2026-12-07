package io.mosiland.citizen.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class EsignetConfigTest {
    @TempDir Path directory;

    @Test void missingKeyFileDisablesSignIn() {
        var env = new MockEnvironment().withProperty("ESIGNET_PRIVATE_JWK_FILE", directory.resolve("missing.jwk").toString());
        var config = new EsignetConfig(env);
        assertFalse(config.configured());
        assertTrue(config.configurationIssue().contains("missing or unreadable"));
    }

    @Test void directoryIsNotASigningKey() {
        var env = new MockEnvironment().withProperty("ESIGNET_PRIVATE_JWK_FILE", directory.toString());
        assertFalse(new EsignetConfig(env).configured());
    }

    @Test void emptyFileDisablesSignIn() throws Exception {
        Path key = Files.createFile(directory.resolve("client.jwk"));
        var env = new MockEnvironment().withProperty("ESIGNET_PRIVATE_JWK_FILE", key.toString());
        assertFalse(new EsignetConfig(env).configured());
    }

    @Test void readableNonemptyFileEnablesConfigurationCheck() throws Exception {
        Path key = Files.writeString(directory.resolve("client.jwk"), "test-fixture");
        var config = new EsignetConfig(new MockEnvironment().withProperty("ESIGNET_PRIVATE_JWK_FILE", key.toString()));
        assertTrue(config.configured());
        assertNull(config.configurationIssue());
    }

    @Test void inlineKeyConfigurationDoesNotRequireFile() {
        var env = new MockEnvironment().withProperty("ESIGNET_PRIVATE_JWK", "test-fixture")
            .withProperty("ESIGNET_PRIVATE_JWK_FILE", directory.resolve("missing.jwk").toString());
        assertTrue(new EsignetConfig(env).configured());
    }

    @Test void localBackchannelModeIsRestrictedToLoopback() {
        var env = new MockEnvironment().withProperty("ESIGNET_USERINFO_MODE", "local-backchannel");
        var config = new EsignetConfig(env);
        assertTrue(config.localBackchannelUserinfoMode());
        env.setProperty("APP_ORIGIN", "https://portal.example");
        assertThrows(IllegalArgumentException.class, config::localBackchannelUserinfoMode);
    }

    @Test void formerModeValueRemainsLocalOnly() {
        var env = new MockEnvironment().withProperty("ESIGNET_USERINFO_MODE", "health-portal");
        var config = new EsignetConfig(env);
        assertTrue(config.localBackchannelUserinfoMode());
        env.setProperty("APP_ORIGIN", "https://portal.example");
        assertThrows(IllegalArgumentException.class, config::localBackchannelUserinfoMode);
    }
}
