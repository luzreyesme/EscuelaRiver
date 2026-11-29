package pe.uch.intro_spring_mvc.model;

import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import jakarta.persistence.*;

/** Usuario que puede iniciar sesión. La clave se guarda con hash (PBKDF2), nunca en texto plano. */
@Entity
@Table(name = "usuario")
public class Usuario {

    private static final int ITERACIONES = 120_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(name = "clave_hash", nullable = false, length = 200)
    private String claveHash;

    public Usuario() {
    }

    public Usuario(String username, String nombre, String claveEnTexto) {
        this.username = username;
        this.nombre = nombre;
        this.claveHash = generarHash(claveEnTexto);
    }

    public boolean claveCorrecta(String claveEnTexto) {
        if (claveEnTexto == null || claveHash == null) {
            return false;
        }
        String[] partes = claveHash.split("\\$");
        if (partes.length != 2) {
            return false;
        }
        byte[] sal = Base64.getDecoder().decode(partes[0]);
        byte[] esperado = Base64.getDecoder().decode(partes[1]);
        byte[] actual = derivar(claveEnTexto, sal);
        // comparación en tiempo constante
        int diferencia = esperado.length ^ actual.length;
        for (int i = 0; i < esperado.length && i < actual.length; i++) {
            diferencia |= esperado[i] ^ actual[i];
        }
        return diferencia == 0;
    }

    private static String generarHash(String clave) {
        byte[] sal = new byte[16];
        new SecureRandom().nextBytes(sal);
        return Base64.getEncoder().encodeToString(sal) + "$"
                + Base64.getEncoder().encodeToString(derivar(clave, sal));
    }

    private static byte[] derivar(String clave, byte[] sal) {
        try {
            KeySpec spec = new PBEKeySpec(clave.toCharArray(), sal, ITERACIONES, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo calcular el hash de la clave", e);
        }
    }

    public Integer getId() { return id; }
    public String getUsername() { return username; }
    public String getNombre() { return nombre; }
}
