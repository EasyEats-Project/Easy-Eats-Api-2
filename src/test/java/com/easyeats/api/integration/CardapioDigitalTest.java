package com.easyeats.api.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.easyeats.api.entity.FormaPagamentoEnum;
import com.easyeats.api.entity.OrigemVendaEnum;
import com.easyeats.api.entity.Pedido;
import com.easyeats.api.entity.StatusPedidoEnum;
import com.easyeats.api.entity.StatusVendaEnum;
import com.easyeats.api.entity.TipoVendaEnum;
import com.easyeats.api.entity.Venda;
import com.easyeats.api.integracao.whatsapp.WhatsAppService;
import com.easyeats.api.support.VendaTestBase;

/**
 * Cardápio digital (QR Code): rotas públicas, pedido de delivery/retirada feito pelo cliente e aviso por WhatsApp.
 * O envio real é substituído por um mock do WhatsAppService.
 */
@DisplayName("Cardápio digital")
@TestPropertySource(properties = {
        "integracao.whatsapp.numero-loja=5511988887777",
        "cardapio.limite-pedidos-por-ip=1000"
})
class CardapioDigitalTest extends VendaTestBase {

    @MockitoBean
    private WhatsAppService whatsApp;

    private String pedidoDelivery(String forma, String troco) {
        return """
                {"nome": "Maria Souza", "telefone": "(11) 97777-6666", "tipoEntrega": "DELIVERY",
                 "endereco": {"rua": "Rua das Flores", "numero": "123", "bairro": "Centro", "cidade": "São Paulo"},
                 "formaPagamento": "%s", "trocoPara": %s, "observacao": "Sem cebola",
                 "itens": [{"produtoId": %d, "quantidade": 2}]}
                """.formatted(forma, troco, produto.getId());
    }

    @Test
    @DisplayName("cardápio é público e lista só produtos ativos com preço")
    void cardapioPublico() throws Exception {
        criarProdutoInativo("Antigo", produto.getCategoria(), new BigDecimal("9.00"));

        getSemToken("/publico/cardapio")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categorias.length()").value(1))
                .andExpect(jsonPath("$.categorias[0].nome").value("Lanches"))
                .andExpect(jsonPath("$.categorias[0].produtos.length()").value(1))
                .andExpect(jsonPath("$.categorias[0].produtos[0].nome").value("X-Burger"))
                .andExpect(jsonPath("$.categorias[0].produtos[0].preco").value(25.90))
                .andExpect(jsonPath("$.formasPagamento.length()").value(4));
    }

    @Test
    @DisplayName("pedido de delivery sem login: 201, cria venda DELIVERY do cardápio e comanda ABERTA, e avisa no WhatsApp")
    void pedidoDelivery() throws Exception {
        postSemToken("/publico/cardapio/pedidos", pedidoDelivery("DINHEIRO", "100"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numeroPedido").isNumber())
                .andExpect(jsonPath("$.tipoEntrega").value("DELIVERY"))
                .andExpect(jsonPath("$.total").value(51.80));

        Venda venda = vendaRepository.findAll().getFirst();
        assertThat(venda.getTipo()).isEqualTo(TipoVendaEnum.DELIVERY);
        assertThat(venda.getOrigem()).isEqualTo(OrigemVendaEnum.CARDAPIO_DIGITAL);
        assertThat(venda.getNomeCliente()).isEqualTo("Maria Souza");
        assertThat(venda.getTelefoneCliente()).isEqualTo("11977776666");
        assertThat(venda.getEnderecoEntrega()).isEqualTo("Rua das Flores, 123, Centro, São Paulo");
        assertThat(venda.getFormaPagamentoPrevista()).isEqualTo(FormaPagamentoEnum.DINHEIRO);
        assertThat(venda.getTrocoPara()).isEqualByComparingTo("100");
        assertThat(venda.getMesa()).isNull();
        assertThat(pedidoRepository.findAll()).singleElement()
                .satisfies(p -> assertThat(p.getStatus()).isEqualTo(StatusPedidoEnum.ABERTO));

        // aparece nas vendas abertas do sistema
        get("/vendas/abertas")
                .andExpect(jsonPath("$[0].tipo").value("DELIVERY"))
                .andExpect(jsonPath("$[0].origem").value("CARDAPIO_DIGITAL"))
                .andExpect(jsonPath("$[0].enderecoEntrega").value("Rua das Flores, 123, Centro, São Paulo"));

        verify(whatsApp).enviar(eq("11977776666"), argThat(m -> m.contains("Recebemos seu pedido")
                && m.contains("2x X-Burger") && m.contains("troco para")));
        verify(whatsApp).enviar(eq("5511988887777"), argThat(m -> m.contains("Novo pedido")));
    }

    @Test
    @DisplayName("retirada não exige endereço")
    void pedidoRetirada() throws Exception {
        postSemToken("/publico/cardapio/pedidos", """
                {"nome": "João", "telefone": "11977776666", "tipoEntrega": "RETIRADA", "formaPagamento": "PIX",
                 "itens": [{"produtoId": %d, "quantidade": 1}]}
                """.formatted(produto.getId()))
                .andExpect(status().isCreated());

        Venda venda = vendaRepository.findAll().getFirst();
        assertThat(venda.getTipo()).isEqualTo(TipoVendaEnum.RETIRADA);
        assertThat(venda.getEnderecoEntrega()).isNull();
    }

    @Test
    @DisplayName("delivery sem endereço: 422 e nada é gravado nem enviado")
    void deliverySemEndereco() throws Exception {
        assertRegraNegocio(postSemToken("/publico/cardapio/pedidos", """
                {"nome": "Maria", "telefone": "11977776666", "formaPagamento": "PIX",
                 "itens": [{"produtoId": %d, "quantidade": 1}]}
                """.formatted(produto.getId())), "Informe rua, número e bairro para a entrega");

        assertThat(vendaRepository.count()).isZero();
        verify(whatsApp, never()).enviar(anyString(), anyString());
    }

    @Test
    @DisplayName("telefone inválido e troco menor que o total: 422")
    void validacoes() throws Exception {
        assertRegraNegocio(postSemToken("/publico/cardapio/pedidos", pedidoDelivery("PIX", "null")
                        .replace("(11) 97777-6666", "1234")),
                "Informe um telefone válido com DDD");
        assertRegraNegocio(postSemToken("/publico/cardapio/pedidos", pedidoDelivery("DINHEIRO", "10")),
                "O troco deve ser para um valor maior ou igual ao total do pedido");
        assertThat(vendaRepository.count()).isZero();
    }

    @Test
    @DisplayName("acompanhar pedido sem login: segue a cozinha e a venda, sem expor telefone nem endereço")
    void acompanharPedido() throws Exception {
        String resposta = postSemToken("/publico/cardapio/pedidos", pedidoDelivery("PIX", "null"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.codigoAcompanhamento").isString())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String codigo = JsonPath.read(resposta, "$.codigoAcompanhamento");
        String rota = "/publico/cardapio/pedidos/" + codigo;

        getSemToken(rota)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("RECEBIDO"))
                .andExpect(jsonPath("$.tipoEntrega").value("DELIVERY"))
                .andExpect(jsonPath("$.total").value(51.80))
                .andExpect(jsonPath("$.itens[0].nome").value("X-Burger"))
                .andExpect(jsonPath("$.itens[0].quantidade").value(2))
                .andExpect(jsonPath("$.telefoneCliente").doesNotExist())
                .andExpect(jsonPath("$.enderecoEntrega").doesNotExist());

        Pedido comanda = pedidoRepository.findAll().getFirst();
        comanda.setStatus(StatusPedidoEnum.EM_PREPARO);
        pedidoRepository.save(comanda);
        getSemToken(rota).andExpect(jsonPath("$.situacao").value("EM_PREPARO"));

        comanda = pedidoRepository.findAll().getFirst();
        comanda.setStatus(StatusPedidoEnum.FINALIZADO);
        pedidoRepository.save(comanda);
        getSemToken(rota).andExpect(jsonPath("$.situacao").value("PRONTO"));

        Venda venda = vendaRepository.findAll().getFirst();
        venda.setStatus(StatusVendaEnum.FINALIZADA);
        vendaRepository.save(venda);
        getSemToken(rota).andExpect(jsonPath("$.situacao").value("CONCLUIDO"));
    }

    private String codigoDeUmPedido() throws Exception {
        String resposta = postSemToken("/publico/cardapio/pedidos", pedidoDelivery("PIX", "null"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(resposta, "$.codigoAcompanhamento");
    }

    private void marcarComandasComo(StatusPedidoEnum status) {
        Pedido comanda = pedidoRepository.findAll().getFirst();
        comanda.setStatus(status);
        pedidoRepository.save(comanda);
    }

    @Test
    @DisplayName("cliente confirma a entrega: só com o pedido pronto, e confirmar de novo não muda nada")
    void clienteConfirmaEntrega() throws Exception {
        String codigo = codigoDeUmPedido();
        String rota = "/publico/cardapio/pedidos/" + codigo + "/confirmar-entrega";

        assertRegraNegocio(postSemToken(rota, "{}"), "O pedido ainda não ficou pronto na cozinha");

        marcarComandasComo(StatusPedidoEnum.FINALIZADO);
        postSemToken(rota, "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("CONCLUIDO"))
                .andExpect(jsonPath("$.dataEntrega").isNotEmpty());

        Venda venda = vendaRepository.findAll().getFirst();
        assertThat(venda.getEntregaConfirmadaPor()).isEqualTo("cliente");
        assertThat(venda.getStatus()).isEqualTo(StatusVendaEnum.ABERTA);   // o pagamento segue na conta

        postSemToken(rota, "{}").andExpect(status().isOk());
        postSemToken("/publico/cardapio/pedidos/nao-existe/confirmar-entrega", "{}").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("loja marca o delivery como entregue: aparece nas vendas abertas e no acompanhamento")
    void lojaMarcaEntregue() throws Exception {
        String codigo = codigoDeUmPedido();
        Long idVenda = vendaRepository.findAll().getFirst().getId();

        assertRegraNegocio(post("/vendas/" + idVenda + "/entregar", "{}"), "O pedido ainda não ficou pronto na cozinha");

        marcarComandasComo(StatusPedidoEnum.FINALIZADO);
        post("/vendas/" + idVenda + "/entregar", "{}").andExpect(status().isOk());

        get("/vendas/abertas").andExpect(jsonPath("$[0].dataEntrega").isNotEmpty());
        getSemToken("/publico/cardapio/pedidos/" + codigo).andExpect(jsonPath("$.situacao").value("CONCLUIDO"));
        assertThat(vendaRepository.findAll().getFirst().getEntregaConfirmadaPor()).isNotEqualTo("cliente");
    }

    @Test
    @DisplayName("retirada não pode ser marcada como entregue: 422")
    void retiradaNaoEhEntregue() throws Exception {
        postSemToken("/publico/cardapio/pedidos", """
                {"nome": "João", "telefone": "11977776666", "tipoEntrega": "RETIRADA", "formaPagamento": "PIX",
                 "itens": [{"produtoId": %d, "quantidade": 1}]}
                """.formatted(produto.getId())).andExpect(status().isCreated());
        marcarComandasComo(StatusPedidoEnum.FINALIZADO);
        Long idVenda = vendaRepository.findAll().getFirst().getId();

        assertRegraNegocio(post("/vendas/" + idVenda + "/entregar", "{}"),
                "Só pedidos de delivery podem ser marcados como entregues");
    }

    @Test
    @DisplayName("acompanhar com código inexistente: 404 (o id da venda não serve como código)")
    void acompanharCodigoInexistente() throws Exception {
        postSemToken("/publico/cardapio/pedidos", pedidoDelivery("PIX", "null")).andExpect(status().isCreated());
        Long idVenda = vendaRepository.findAll().getFirst().getId();

        getSemToken("/publico/cardapio/pedidos/" + idVenda).andExpect(status().isNotFound());
        getSemToken("/publico/cardapio/pedidos/nao-existe")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erro").value("Pedido não encontrado. Confira o link recebido ao fazer o pedido."));
    }

    @Test
    @DisplayName("pedido sem itens ou sem forma de pagamento: 400")
    void camposObrigatorios() throws Exception {
        assertErroValidacao(postSemToken("/publico/cardapio/pedidos",
                "{\"nome\": \"Maria\", \"telefone\": \"11977776666\", \"itens\": []}"),
                "itens: Adicione ao menos um item", "formaPagamento: Escolha a forma de pagamento");
    }
}
