package nl.tijsbeek.mapper;

import nl.tijsbeek.entities.Account;
import nl.tijsbeek.entities.AccountJPA;

public class AccountMapper {
    private AccountMapper() {}

    public static Account toDomain(AccountJPA entity) {
        if (entity.getPasswordHash() == null) {
            return Account.withoutPassword(entity.getId(), entity.getName(), entity.getEmail());
        } else {
            return new Account(entity.getId(), entity.getName(), entity.getEmail(), entity.getPasswordHash());
        }
    }

    public static AccountJPA toJpa(Account account) {
        return new AccountJPA(account.getId(), account.getName(), account.getEmail(), account.getPasswordHash());
    }
}
