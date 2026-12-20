package pt.amigosdasogra.tv;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.spec.RSAKeyGenParameterSpec;
import java.security.MessageDigest;
import java.util.Arrays;

/** Device-bound signing identity. The private key never leaves Android Keystore. */
public final class DeviceIdentity {
    private static final String KEY_ALIAS = "amigosdasogra_tv_device_signing_v1";

    private DeviceIdentity() {}

    public static String getOrCreatePublicKeyBase64() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);

        if (!keyStore.containsAlias(KEY_ALIAS)) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore"
            );
            KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY
            )
                .setKeySize(2048)
                .setAlgorithmParameterSpec(new RSAKeyGenParameterSpec(
                    2048, RSAKeyGenParameterSpec.F4
                ))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                .setUserAuthenticationRequired(false)
                .build();
            generator.initialize(spec);
            generator.generateKeyPair();
        }

        KeyStore.Entry entry = keyStore.getEntry(KEY_ALIAS, null);
        if (!(entry instanceof KeyStore.PrivateKeyEntry)) {
            throw new IllegalStateException("Device signing key unavailable");
        }
        KeyStore.PrivateKeyEntry privateEntry = (KeyStore.PrivateKeyEntry) entry;
        return Base64.encodeToString(
            privateEntry.getCertificate().getPublicKey().getEncoded(),
            Base64.NO_WRAP
        );
    }

    public static String signChallenge(byte[] challenge) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        KeyStore.Entry entry = keyStore.getEntry(KEY_ALIAS, null);
        if (!(entry instanceof KeyStore.PrivateKeyEntry)) {
            throw new IllegalStateException("Device signing key unavailable");
        }
        java.security.Signature signature = java.security.Signature.getInstance("SHA256withRSA");
        signature.initSign(((KeyStore.PrivateKeyEntry) entry).getPrivateKey());
        signature.update(challenge);
        return Base64.encodeToString(signature.sign(), Base64.NO_WRAP);
    }

    /** Local smoke test: verifies a Keystore signature with its matching public key. */
    public static boolean selfTest() throws Exception {
        byte[] challenge = new byte[32];
        new java.security.SecureRandom().nextBytes(challenge);
        String signatureBase64 = signChallenge(challenge);

        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        KeyStore.PrivateKeyEntry entry =
            (KeyStore.PrivateKeyEntry) keyStore.getEntry(KEY_ALIAS, null);

        java.security.Signature verifier =
            java.security.Signature.getInstance("SHA256withRSA");
        verifier.initVerify(entry.getCertificate().getPublicKey());
        verifier.update(challenge);
        return verifier.verify(Base64.decode(signatureBase64, Base64.NO_WRAP));
    }
}
