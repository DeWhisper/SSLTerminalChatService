package src;
import java.math.BigInteger;
import java.security.KeyPair;
import java.security.cert.X509Certificate;
import java.util.Date;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;

/**
 * Utility class for generating self-signed X.509 certificates
 * Uses Bouncy Castle lib for certificate creating
 */
public class SelfSignedCertificate {
    /**
     * Generates a self-signed X.509 certificate
     * @param dn        Distinguished name (e.g "CN=ChatServer")
     * @param keyPair   RSA key pair used for signing and public key
     * @return          Self-signed X509Certificate
     * @throws Exception
     */
    public static X509Certificate generate(String dn, KeyPair keyPair) throws Exception {
        // Current time used for validity period
        long now = System.currentTimeMillis();

        // Validity start date
        Date startDate = new Date(now);

        // Certificate end date (1 year from creation)
        Date endDate = new Date(now + 365L * 24 * 60 * 60 * 1000);

        // Distinguished name from issuer and subject, in this case the subject is the issuer
        X500Name name = new X500Name(dn);
        
        // Serial number (based on timestamp)
        BigInteger serial = BigInteger.valueOf(now);

        // Create X509 certificate builder with all data
        X509v3CertificateBuilder certificateBuilder = 
            new JcaX509v3CertificateBuilder(name, serial, startDate, endDate, name, keyPair.getPublic());
        
        // Create content signer using SHA-256 and RSA
        ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(keyPair.getPrivate());

        // Return converted bouncy castle certificate (Converted to Java X509Certificate)
        return new JcaX509CertificateConverter().getCertificate(certificateBuilder.build(signer));
    }
}
