package com.db.ar.cristian.aurora_api_test.test;

import com.db.ar.cristian.aurora_api_test.config.BaseApiTestSetup;
import com.db.ar.cristian.aurora_api_test.model.EmprestimoRequest;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;
import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;

public class EmprestimoJsonSchemaTest extends BaseApiTestSetup {

    @Test
    public void emprestimoJsonSchemaTest(){
        var accountId = openAccount(authSpec, TipoConta.CORRENTE);
        var emprestimoRequest = new EmprestimoRequest(accountId, 15000.0f,
                                    36, clienteRendaNormal.email(), clienteRendaNormal.senha(), "");

        given()
                .spec(authSpec)
                .body(emprestimoRequest)
        .when()
                .post("/emprestimos")
        .then()
                .log().ifValidationFails()
                .statusCode(201)
                .body(matchesJsonSchemaInClasspath("schemas/emprestimo-schema.json"));

    }

}
