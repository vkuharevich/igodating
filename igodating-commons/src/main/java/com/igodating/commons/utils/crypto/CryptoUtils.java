package com.igodating.commons.utils.crypto;

import com.igodating.commons.utils.SignException;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.log4j.Log4j2;
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.openssl.PEMDecryptorProvider;
import org.bouncycastle.openssl.PEMEncryptedKeyPair;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8DecryptorProviderBuilder;
import org.bouncycastle.openssl.jcajce.JcePEMDecryptorProviderBuilder;
import org.bouncycastle.operator.InputDecryptorProvider;
import org.bouncycastle.pkcs.PKCS8EncryptedPrivateKeyInfo;

import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.EncodedKeySpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;

@UtilityClass
@Log4j2
public class CryptoUtils {

    @SneakyThrows
    public PrivateKey getPrivateKey(String privateKey) {
        final Reader reader = new StringReader(privateKey);
        return getPrivateKey(reader, null);
    }

    @SneakyThrows
    public PrivateKey getPrivateKey(String privateKey, String password) {
        final Reader reader = new StringReader(privateKey);
        return getPrivateKey(reader, password);
    }

    public boolean verifySha256WithRsa(PublicKey publicKey, byte[] checkSum, byte[] sign) {
        return verify(publicKey, "SHA256WithRSA", checkSum, sign);
    }

    public boolean verify(X509Certificate x509Certificate, String algorithm, byte[] checkSum, byte[] sign) {
        try {
            final Signature instance = Signature.getInstance(algorithm);
            instance.initVerify(x509Certificate);
            instance.update(sign);
            return instance.verify(checkSum);
        } catch (NoSuchAlgorithmException | InvalidKeyException | SignatureException e) {
            throw new SignException(e);
        }
    }

    public boolean verify(PublicKey publicKey, String algorithm, byte[] checkSum, byte[] sign) {
        try {
            final Signature instance = Signature.getInstance(algorithm);
            instance.initVerify(publicKey);
            instance.update(sign);
            return instance.verify(checkSum);
        } catch (NoSuchAlgorithmException | InvalidKeyException | SignatureException e) {
            throw new SignException(e);
        }
    }

    @SneakyThrows
    public byte[] signSHA256withRSAData(byte[] data, String privateBase64Key) {
        final KeyFactory keyFactory = KeyFactory.getInstance("RSA");
        final EncodedKeySpec privateKeySpec = new PKCS8EncodedKeySpec(Base64.getDecoder().decode(privateBase64Key));
        final PrivateKey privateKey = keyFactory.generatePrivate(privateKeySpec);
        return signData(privateKey, "SHA256withRSA", data);
    }

    @SneakyThrows
    public byte[] signSHA256withRSAData(byte[] data, PrivateKey privateKey) {
        return signData(privateKey, "SHA256withRSA", data);
    }

    public byte[] signData(PrivateKey privateKey, String jcaName, byte[] data) {
        try {
            final Signature signature = Signature.getInstance(jcaName);
            signature.initSign(privateKey);
            signature.update(data);
            return signature.sign();
        } catch (NoSuchAlgorithmException e) {
            throw new SignException("Unavailable Signature algorithm '" + jcaName + "'.", e);
        } catch (InvalidKeyException e) {
            throw new SignException("Invalid " + privateKey.getAlgorithm() + " PrivateKey. " + e.getMessage(), e);
        } catch (SignatureException e) {
            throw new SignException("Unable to calculate signature using " + privateKey.getAlgorithm() + " private key. " + e.getMessage(), e);
        }
    }

    @SneakyThrows
    public X509Certificate getCert(Path path) {
        return getCert(Files.newBufferedReader(path));
    }

    @SneakyThrows
    public PublicKey getPublicKey(String publicKey) {
        final Reader reader = new StringReader(publicKey);
        return getPublicKey(reader);
    }

    @SneakyThrows
    public PrivateKey getPrivateKey(Path filePath) {
        final Reader reader = Files.newBufferedReader(filePath);
        return getPrivateKey(reader, null);
    }

    @SneakyThrows
    public PrivateKey getPrivateKey(Path filePath, String password) {
        final Reader reader = Files.newBufferedReader(filePath);
        return getPrivateKey(reader, password);
    }

    @SneakyThrows
    public PublicKey getPublicKey(Path filePath) {
        final Reader reader = Files.newBufferedReader(filePath);
        return getPublicKey(reader);
    }


    @SneakyThrows
    private PrivateKey getPrivateKey(Reader reader, String password) {
        JcaPEMKeyConverter converter = new JcaPEMKeyConverter();

        try (PEMParser pemParser = new PEMParser(reader)) {
            final Object o = pemParser.readObject();
            if (o instanceof PrivateKeyInfo) {
                return converter.getPrivateKey((PrivateKeyInfo) o);
            }
            if (o instanceof PKCS8EncryptedPrivateKeyInfo) {
                final InputDecryptorProvider build = new JceOpenSSLPKCS8DecryptorProviderBuilder()
                        .build(password.toCharArray());
                return converter.getPrivateKey(((PKCS8EncryptedPrivateKeyInfo) o).decryptPrivateKeyInfo(build));
            }
            if (o instanceof PEMEncryptedKeyPair ckp) {
                PEMDecryptorProvider decProv = new JcePEMDecryptorProviderBuilder().build(password.toCharArray());
                return converter.getKeyPair(ckp.decryptKeyPair(decProv)).getPrivate();
            } else {
                return converter.getKeyPair((PEMKeyPair) o).getPrivate();
            }
        }
    }

    @SneakyThrows
    public X509Certificate getCert(Reader reader) {
        final JcaX509CertificateConverter jcaX509CertificateConverter = new JcaX509CertificateConverter();
        try (PEMParser pemParser = new PEMParser(reader)) {
            return jcaX509CertificateConverter.getCertificate((X509CertificateHolder) pemParser.readObject());
        }
    }


    @SneakyThrows
    private PublicKey getPublicKey(Reader reader) {
        JcaPEMKeyConverter converter = new JcaPEMKeyConverter();
        try (PEMParser pemParser = new PEMParser(reader)) {
            return converter.getPublicKey((SubjectPublicKeyInfo) pemParser.readObject());
        }
    }


    public byte[] generateVector(byte[] vector, int length) {
        final byte[] keyBytesIv = new byte[length];
        System.arraycopy(vector, 0, keyBytesIv, 0, Math.min(vector.length, length));
        return keyBytesIv;
    }

    public boolean hasInitVector(String method) {
        if (method.contains("ECB")) {
            return false;
        }
        return switch (method) {
            case "PBEWITHSHA1AND128BITRC4", "PBEWITHSHA1AND40BITRC4", "PBEWITHSHAAND128BITRC4",
                 "PBEWITHSHAAND40BITRC4" -> false;
            default -> true;
        };
    }
}
