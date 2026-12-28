package com.fractalarena.app;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Base64;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.SignatureException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

@CapacitorPlugin(name = "UpdateSignature")
public class UpdateSignaturePlugin extends Plugin {
    static final String APP_ID = "com.fractalarena.app";
    static final String CHANNEL = "production";
    private static final String RELEASE_PREFIX = "/Arthefacte/fractal-arena-mobile/releases/download/";

    @PluginMethod
    public void verify(PluginCall call) {
        try {
            verifyManifest(
                getSigningPublicKey(),
                call.getString("appId"),
                call.getString("channel"),
                call.getString("version"),
                call.getString("url"),
                call.getString("size"),
                call.getString("checksum"),
                call.getString("signature")
            );
            call.resolve();
        } catch (Exception error) {
            call.reject("Mise à jour non authentifiée.");
        }
    }

    static void verifyManifest(
        PublicKey key,
        String appId,
        String channel,
        String version,
        String url,
        String size,
        String checksum,
        String encodedSignature
    ) throws Exception {
        String statement = canonicalUpdate(appId, channel, version, url, size, checksum);
        if (key == null || encodedSignature == null || !encodedSignature.matches("^[A-Za-z0-9+/]+={0,2}$")) {
            throw new SignatureException("signature absente ou invalide");
        }
        byte[] signatureBytes;
        try {
            signatureBytes = Base64.decode(encodedSignature, Base64.DEFAULT);
        } catch (IllegalArgumentException error) {
            throw new SignatureException("signature illisible");
        }
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(key);
        verifier.update(statement.getBytes(StandardCharsets.UTF_8));
        if (!verifier.verify(signatureBytes)) throw new SignatureException("signature refusée");
    }

    static String canonicalUpdate(String appId, String channel, String version, String url, String size, String checksum)
        throws Exception {
        if (!APP_ID.equals(appId) || !CHANNEL.equals(channel)) throw new IllegalArgumentException("cible inconnue");
        if (version == null || !version.matches("^\\d+(?:\\.\\d+)*$")) throw new IllegalArgumentException("version invalide");
        if (size == null || !size.matches("^[1-9]\\d*$")) throw new IllegalArgumentException("taille invalide");
        try {
            if (Long.parseLong(size) <= 0) throw new IllegalArgumentException("taille invalide");
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("taille invalide");
        }
        if (checksum == null || !checksum.matches("^[a-f0-9]{64}$")) throw new IllegalArgumentException("SHA-256 invalide");

        URI parsed = new URI(url);
        String expectedPath = RELEASE_PREFIX + "v" + version.split("\\.")[0] + "/bundle-" + version + ".zip";
        if (!"https".equals(parsed.getScheme()) || !"github.com".equals(parsed.getHost()) || parsed.getPort() != -1 ||
            parsed.getUserInfo() != null || parsed.getQuery() != null || parsed.getFragment() != null ||
            !expectedPath.equals(parsed.getRawPath())) {
            throw new IllegalArgumentException("URL non approuvée");
        }

        return "appId=" + appId + "\n" +
            "channel=" + channel + "\n" +
            "version=" + version + "\n" +
            "url=" + url + "\n" +
            "size=" + size + "\n" +
            "sha256=" + checksum + "\n";
    }

    protected PublicKey getSigningPublicKey() throws Exception {
        PackageManager manager = getContext().getPackageManager();
        PackageInfo info;
        android.content.pm.Signature[] signers;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info = manager.getPackageInfo(getContext().getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
            signers = info.signingInfo.getApkContentsSigners();
        } else {
            info = manager.getPackageInfo(getContext().getPackageName(), PackageManager.GET_SIGNATURES);
            signers = info.signatures;
        }
        if (signers == null || signers.length != 1) throw new GeneralSecurityException("signataire APK ambigu");
        X509Certificate certificate = (X509Certificate) CertificateFactory.getInstance("X.509")
            .generateCertificate(new ByteArrayInputStream(signers[0].toByteArray()));
        return certificate.getPublicKey();
    }
}
