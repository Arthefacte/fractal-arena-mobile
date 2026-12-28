package com.fractalarena.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.Base64;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, manifest = Config.NONE)
public class UpdateSignaturePluginTest {
    private static final String APP_ID = "com.fractalarena.app";
    private static final String CHANNEL = "production";
    private static final String VERSION = "386.1";
    private static final String URL = "https://github.com/Arthefacte/fractal-arena-mobile/releases/download/v386/bundle-386.1.zip";
    private static final String SIZE = "41943040";
    private static final String CHECKSUM = "8057b337a2ec0d4915853f4668883cda570f43499e3fdf17e0a64fe0e83a685a";
    private static KeyPair keys;

    @BeforeClass
    public static void createKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keys = generator.generateKeyPair();
    }

    @Test
    public void signedPublisherManifestIsAccepted() throws Exception {
        assertEquals(
            "appId=com.fractalarena.app\n" +
            "channel=production\n" +
            "version=386.1\n" +
            "url=https://github.com/Arthefacte/fractal-arena-mobile/releases/download/v386/bundle-386.1.zip\n" +
            "size=41943040\n" +
            "sha256=8057b337a2ec0d4915853f4668883cda570f43499e3fdf17e0a64fe0e83a685a\n",
            UpdateSignaturePlugin.canonicalUpdate(APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM)
        );
        String signature = sign(APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM);
        UpdateSignaturePlugin.verifyManifest(keys.getPublic(), APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM, signature);
    }

    @Test
    public void changingAnySignedFieldIsRejected() throws Exception {
        String signature = sign(APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM);
        String[][] changed = {
            { "com.attacker.app", CHANNEL, VERSION, URL, SIZE, CHECKSUM },
            { APP_ID, "preview", VERSION, URL, SIZE, CHECKSUM },
            { APP_ID, CHANNEL, "999999", URL, SIZE, CHECKSUM },
            { APP_ID, CHANNEL, VERSION, "https://attacker.invalid/bundle.zip", SIZE, CHECKSUM },
            { APP_ID, CHANNEL, VERSION, URL, "1", CHECKSUM },
            { APP_ID, CHANNEL, VERSION, URL, SIZE, "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa" },
        };
        for (String[] manifest : changed) {
            expectRejected(manifest[0], manifest[1], manifest[2], manifest[3], manifest[4], manifest[5], signature);
        }
    }

    @Test
    public void missingOrUnknownSignatureIsRejected() throws Exception {
        expectRejected(APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM, null);

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair unknown = generator.generateKeyPair();
        String statement = UpdateSignaturePlugin.canonicalUpdate(APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(unknown.getPrivate());
        signer.update(statement.getBytes(StandardCharsets.UTF_8));
        expectRejected(APP_ID, CHANNEL, VERSION, URL, SIZE, CHECKSUM,
            Base64.getEncoder().encodeToString(signer.sign()));
    }

    private static String sign(String appId, String channel, String version, String url, String size, String checksum)
        throws Exception {
        String statement = UpdateSignaturePlugin.canonicalUpdate(appId, channel, version, url, size, checksum);
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(keys.getPrivate());
        signer.update(statement.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signer.sign());
    }

    private static void expectRejected(
        String appId,
        String channel,
        String version,
        String url,
        String size,
        String checksum,
        String signature
    ) {
        try {
            UpdateSignaturePlugin.verifyManifest(keys.getPublic(), appId, channel, version, url, size, checksum, signature);
            fail("unsigned, altered, or unapproved update metadata must be rejected");
        } catch (Exception expected) {
            // Expected: no rejected statement may authorize a native download.
        }
    }
}
