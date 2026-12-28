import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.Base64;
import java.util.Properties;

/** Signs one canonical update statement from stdin with the Android release key. */
class SignUpdate {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("usage: SignUpdate <keystore.properties>");

        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(Path.of(args[0]))) {
            properties.load(input);
        }
        Path storePath = Path.of(required(properties, "storeFile"));
        char[] storePassword = required(properties, "storePassword").toCharArray();
        char[] keyPassword = required(properties, "keyPassword").toCharArray();
        String alias = required(properties, "keyAlias");

        KeyStore store = KeyStore.getInstance(storePath.toFile(), storePassword);
        PrivateKey key = (PrivateKey) store.getKey(alias, keyPassword);
        if (key == null) throw new IllegalArgumentException("clé privée de release introuvable");

        byte[] statement = System.in.readAllBytes();
        if (statement.length == 0) throw new IllegalArgumentException("déclaration de mise à jour vide");
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(key);
        signer.update(statement);
        System.out.println(Base64.getEncoder().encodeToString(signer.sign()));
    }

    private static String required(Properties properties, String name) {
        String value = properties.getProperty(name);
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " absent");
        return value;
    }
}
