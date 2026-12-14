package com.db.ar.cristian.aurora_api_test.factory;

import com.db.ar.cristian.aurora_api_test.model.ClientRequest;
import net.datafaker.Faker;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

public class ClientFactory {

    public static final Faker faker = new Faker(Locale.of("pt-BR"));

    static final String CPF = faker.cpf().valid();
    static final String PW = "#Qwerty123";
    static final String email =  faker.internet().emailAddress();

    public static ClientRequest validClientRequest() {
        String nome = LocalDateTime.now() + "-Cristian";

        return new ClientRequest(nome, CPF, email,
                                 LocalDate.of(1992, 8, 10),
                                 new BigDecimal("5000"), PW);
    }

    public static ClientRequest validCustomRendaClientRequest(String renda) {
        String nome = LocalDateTime.now() + "-Cristian_Rico";
        String cpfAltaRenda = faker.cpf().valid();
        String emailAltaRenda = faker.internet().emailAddress();

        return new ClientRequest(nome, cpfAltaRenda, emailAltaRenda,
                                 LocalDate.of(1992, 8, 10),
                                 new BigDecimal(renda), "senha123");
    }
}
