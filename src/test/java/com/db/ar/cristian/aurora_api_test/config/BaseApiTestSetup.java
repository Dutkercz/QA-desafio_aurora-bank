package com.db.ar.cristian.aurora_api_test.config;

import com.db.ar.cristian.aurora_api_test.factory.ClientFactory;
import com.db.ar.cristian.aurora_api_test.model.AccountRequest;
import com.db.ar.cristian.aurora_api_test.model.ClientRequest;
import com.db.ar.cristian.aurora_api_test.model.CustomTimeRequest;
import com.db.ar.cristian.aurora_api_test.model.LoginRequest;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.testng.annotations.BeforeSuite;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

public abstract class BaseApiTestSetup {

    protected static RequestSpecification publicSpec;
    protected static RequestSpecification authSpec;
    protected static Integer accountId;
    protected static ClientRequest clienteRendaNormal;



    @BeforeSuite
    public void setup() {
        RestAssured.baseURI = "http://localhost:8080/api";

        publicSpec = new RequestSpecBuilder()
                .setContentType(ContentType.JSON)
                .setAccept(ContentType.JSON).build();

        clienteRendaNormal = ClientFactory.validClientRequest();
        var clientLogin = new LoginRequest(clienteRendaNormal.cpf(), clienteRendaNormal.senha());

        var clientId = registerClient(clienteRendaNormal);
        var token = getLoginToken(clientLogin);

        authSpec = new RequestSpecBuilder()
                .addRequestSpecification(publicSpec)
                .addHeader("Authorization", "Bearer "+ token)
                .build();

        accountId = given(authSpec)
                .body(new AccountRequest("CORRENTE"))
                .when()
                    .post("/contas")
                .then()
                .log().ifValidationFails()
                .statusCode(201)
                .body("id", is(notNullValue()))
                .body("clienteId", is(clientId))
                .extract().path("id");
    }

    public static void resetTime(){
        given()
            .spec(publicSpec)
        .when()
            .delete("/suporte/relogio")
        .then()
            .statusCode(200);
    }

    public static void customTime(Integer hora, Integer minuto, Integer segundo, Boolean fixo) {
        var baseDate = LocalDate.of(2026, 12, 14);
        var customTime = LocalTime.of(hora, minuto, segundo);
        given()
            .spec(publicSpec)
            .body(new CustomTimeRequest(LocalDateTime.of(baseDate, customTime), fixo))
        .when()
            .post("/suporte/relogio")
        .then()
            .statusCode(200);
    }


    protected static String getLoginToken(LoginRequest login) {
        return given()
                .spec(publicSpec)
                .body(login)
            .when()
                .post("/auth/login")
            .then()
                .log().all()
                .statusCode(200).body("token", is(notNullValue()))
                .extract().path("token");
    }

    protected static Integer registerClient(ClientRequest client) {
        return given(publicSpec)
            .body(client)
        .when()
            .post("/clientes")
        .then()
            .log().all()
            .statusCode(201)
            .body("id", is(notNullValue()))
            .extract().path("id");
    }

}
