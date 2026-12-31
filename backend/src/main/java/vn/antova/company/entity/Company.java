package vn.antova.company.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.UUID;

@Entity
@Table(name = "company")
public class Company {

    /** 10 byte là 80 bit, không đoán được dù thử liên tục. */
    private static final int INVITE_CODE_BYTES = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    private String name;
    private String inviteCode;

    protected Company() {}

    public Company(String name) {
        this.name = name;
        this.inviteCode = newInviteCode();
    }

    private static String newInviteCode() {
        var bytes = new byte[INVITE_CODE_BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().withUpperCase().formatHex(bytes);
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getInviteCode() {
        return inviteCode;
    }
}
