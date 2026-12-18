package com.easyeats.api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.easyeats.api.entity.FormaPagamentoEnum;
import com.easyeats.api.entity.TipoVendaEnum;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * O que o cliente do cardápio digital vê ao acompanhar o pedido. Não traz telefone nem endereço: quem tem o
 * código só precisa saber em que pé está o pedido.
 */
@Schema(description = "Situação do pedido feito no cardápio digital")
public record AcompanhamentoPedidoDto(
        Long numeroPedido,
        TipoVendaEnum tipoEntrega,

        @Schema(description = "RECEBIDO, EM_PREPARO, PRONTO, CONCLUIDO ou CANCELADO", example = "EM_PREPARO")
        Situacao situacao,

        String nomeCliente,
        BigDecimal total,
        FormaPagamentoEnum formaPagamento,
        LocalDateTime dataPedido,
        LocalDateTime dataAtualizacao,
        List<Item> itens,

        @Schema(description = "Delivery: quando foi entregue. Vazio enquanto não foi entregue")
        LocalDateTime dataEntrega
) {

    public enum Situacao {
        /** A cozinha ainda não começou. */
        RECEBIDO,
        /** Pelo menos uma comanda está em preparo. */
        EM_PREPARO,
        /** Tudo pronto: saiu para entrega ou está esperando a retirada. */
        PRONTO,
        /** Delivery marcado como entregue (pela loja ou pelo cliente), ou venda finalizada. */
        CONCLUIDO,
        CANCELADO
    }

    public record Item(String nome, Integer quantidade) {
    }
}
