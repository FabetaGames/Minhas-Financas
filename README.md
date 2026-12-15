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

## Como o APK é gerado

Cada envio para a branch `main` roda o GitHub Actions (`.github/workflows/build.yml`): testa, compila e publica o APK em Releases.

## Assinatura

O APK é assinado com `keystore/minhas-financas.jks`, que está no repositório. Assim, cada versão instala por cima da anterior. Para usar uma chave própria, cadastre nos *Secrets* do repositório: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`.
