package com.db.ar.cristian.aurora_api_test.factory;

import com.db.ar.cristian.aurora_api_test.model.ClientRequest;
import net.datafaker.Faker;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

public class ClientFactory {

    private static final Faker FAKER = new Faker(Locale.of("pt-BR"));

    public static ClientRequest validClientRequest() {
        return validCustomRendaClientRequest("5000");
    }

    public static ClientRequest validCustomRendaClientRequest(String renda) {
        String nome = LocalDateTime.now() + "-Cristian";
        String cpf = FAKER.cpf().valid();
        String email = FAKER.internet().emailAddress();

        return new ClientRequest(nome, cpf, email,
                                 LocalDate.of(1992, 8, 10),
                                 new BigDecimal(renda), "senha123");
    }
}
