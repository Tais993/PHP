package nl.tijsbeek.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;

@Entity
@Table(name = "account_identity")
@IdClass(ExternalIdentityJPA.Key.class)
public class ExternalIdentityJPA {

    public record Key(ExternalIdentityProvider provider, String subject) implements Serializable {}

    @Id
    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private ExternalIdentityProvider provider;

    @Id
    @Column(columnDefinition = "text")
    private String subject;

    @Column(name = "account_id", nullable = false)
    private long accountId;

    @Column(columnDefinition = "text")
    private String login;

    protected ExternalIdentityJPA() {
        // Required by JPA
    }

    public ExternalIdentityJPA(long accountId, ExternalIdentityProvider provider, String subject, String login) {
        this.login = login;
        this.accountId = accountId;
        this.provider = provider;
        this.subject = subject;
    }

    public long getAccountId() {
        return accountId;
    }

    public ExternalIdentityProvider getProvider() {
        return provider;
    }

    public String getLogin() {
        return login;
    }

    public String getSubject() {
        return subject;
    }
}
