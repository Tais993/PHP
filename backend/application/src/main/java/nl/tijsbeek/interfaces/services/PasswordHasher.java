package nl.tijsbeek.interfaces.services;

public interface PasswordHasher {

    String encode(String password);

    boolean matches(String password, String encodedPassword);
}
