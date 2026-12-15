# Minhas Finanças

App Android nativo (Kotlin + Jetpack Compose), feito a partir do visual do **FBT Finanças**, mas **sem planilha**: a renda, as contas e os lançamentos ficam salvos no próprio celular.

## Baixar e instalar

1. Abra **[Releases](../../releases/latest)** pelo celular e baixe o `MinhasFinancas-N.apk`.
2. Toque no arquivo e permita "instalar apps desconhecidos" quando o Android pedir.

Para atualizar, instale a versão nova por cima: os dados continuam salvos.

## Abas

| Aba | O que tem |
|---|---|
| **Resumo** | Planejamento de cada pagamento do mês (ex.: Salário dia 01 e Salário dia 15): entrada, contas, sobra ou falta, para onde vai o dinheiro, próximos meses, parcelamentos e contas sem data final. Marque cada conta como paga. |
| **Lançamentos** | Gastos e receitas do dia a dia, com busca e filtros. Cada um entra no pagamento da quinzena certa. |
| **Info** | O que era a aba "info" da planilha e as abas dos cartões. **Minha renda:** CLT (salário bruto, adicionais, descontos, adiantamento) ou autônomo (por dia, semana, quinzena ou mês), com holerite estimado. **Contas e cartões:** contas fixas, parceladas ("parcela 6 de 11") e únicas, agrupadas por cartão. |
| **Ajustes** | Backup em arquivo (salvar e restaurar) e apagar dados. |

### Cálculos

- **CLT:** INSS progressivo e IRRF de 2026, com a redução da Lei 15.270/2025 (isenção até R$ 5.000 e redução até R$ 7.350), usando a menor base entre deduções legais e desconto simplificado.
- **Autônomo:** os pagamentos de cada quinzena contam os dias úteis (ou os dias de pagamento semanal) do calendário real do mês. Contribuição MEI/INSS e custos do trabalho entram como contas automáticas.

Os testes em `app/src/test` conferem esses cálculos a cada compilação.

## Planilha do Google (opcional)

Na aba **Info → Planilha**, toque em **Conectar com o Google** e escolha a conta. O app cria a planilha
**Minhas Finanças** no seu Drive e a atualiza sozinho alguns segundos depois de cada mudança, com as abas
**info**, **Despesas do Mês** (um bloco por salário: Despesas, Parcelas, Valor, Próx Mês, Próx 2 Mês, Total, Sobra / Falta),
**uma aba por cartão ou grupo** e **Lançamentos**. O app pede só a permissão `drive.file`: enxerga apenas as planilhas que ele criou.

### Configuração do Google Cloud (uma vez, feita pelo dono do app)

1. Em [console.cloud.google.com](https://console.cloud.google.com), crie um projeto (ex.: "Minhas Financas").
2. **APIs e serviços → Biblioteca**: ative a **Google Sheets API**.
3. **Google Auth Platform → Começar**: nome do app "Minhas Finanças", seu e-mail de suporte, público **Externo**, seu e-mail de contato. Concorde e crie.
4. **Google Auth Platform → Acesso a dados → Adicionar escopos**: marque `.../auth/drive.file` e salve.
5. **Google Auth Platform → Clientes → Criar cliente**: tipo **Android**, pacote `com.fabeta.minhasfinancas`,
   SHA-1 `94:E4:FA:D6:54:EE:25:56:2A:4B:B1:89:0C:10:68:EF:2A:05:9B:52`.
6. **Google Auth Platform → Público → Publicar app** (sai do modo de teste, para qualquer conta Google conseguir conectar).

As mudanças podem levar de 5 minutos a algumas horas para valer. Se trocar a chave de assinatura do APK, atualize o SHA-1 no passo 5.

### Alternativa: Apps Script

Em **Info → Planilha → Outro jeito**, o app copia um script (`apps-script/Planilha.gs`) para colar em
**Extensões → Apps Script** de uma planilha em branco e implantar como **App da Web**.

## Como o APK é gerado

Cada envio para a branch `main` roda o GitHub Actions (`.github/workflows/build.yml`): testa, compila e publica o APK em Releases.

## Assinatura

O APK é assinado com `keystore/minhas-financas.jks`, que está no repositório. Assim, cada versão instala por cima da anterior. Para usar uma chave própria, cadastre nos *Secrets* do repositório: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`.
