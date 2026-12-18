package nl.tijsbeek.entities;

import jakarta.persistence.*;

@Entity
@Table(name = "account")
public class AccountJPA {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, length = Account.MAX_EMAIL_LENGTH)
    private String email;

    @Column(name = "password_hash", columnDefinition = "text")
    private String passwordHash;

    protected AccountJPA() {
        // Required by JPA
    }

    public AccountJPA(Long id, String email, String passwordHash) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public Long getId() {
        return id;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}
