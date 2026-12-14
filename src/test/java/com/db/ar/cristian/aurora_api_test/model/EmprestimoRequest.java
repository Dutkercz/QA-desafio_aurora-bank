package com.db.ar.cristian.aurora_api_test.model;

public record EmprestimoRequest(
        Integer contaId,
        Float valor,
        Integer parcelas,
        String email,
        String senha,
        String motivo) {
}
