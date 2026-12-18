package com.easyeats.api.dto;

import java.math.BigDecimal;

import com.easyeats.api.entity.FormaPagamentoEnum;
import com.easyeats.api.entity.TipoVendaEnum;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Confirmação do pedido feito no cardápio digital")
public record PedidoCardapioCriadoDto(
        Long numeroPedido,
        TipoVendaEnum tipoEntrega,
        BigDecimal total,
        FormaPagamentoEnum formaPagamento,

        @Schema(description = "Código para acompanhar o pedido em GET /publico/cardapio/pedidos/{codigo}",
                example = "3f2b8c1e-9a4d-4e57-8b0f-2c6d1a7e9f10")
        String codigoAcompanhamento
) {
}
