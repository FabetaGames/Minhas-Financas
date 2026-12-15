# Minhas Finanças

App Android de controle financeiro pessoal. Não usa planilha nem internet: todos os dados ficam salvos no próprio celular.

## Baixar e instalar

1. Abra a página **[Releases](../../releases/latest)** pelo celular.
2. Baixe o arquivo `MinhasFinancas.apk`.
3. Toque no arquivo baixado e permita "instalar apps desconhecidos" quando o Android pedir.

Para atualizar, instale a versão nova por cima da antiga. Seus dados continuam salvos.

## Abas

| Aba | O que tem |
|---|---|
| **Resumo** | Saldo do mês, entradas e saídas, gastos por categoria, últimos 6 meses e últimos lançamentos |
| **Lançamentos** | Receitas e despesas por dia, filtros, busca e lançamentos repetidos (parcelas) |
| **Orçamento** | Limite por categoria, barras de quanto já foi gasto e sugestão de limites pela regra 50/30/20 |
| **Config** | Perfil de renda (CLT ou autônomo), categorias, backup e restauração |

### Perfil de renda

- **CLT:** salário bruto e adicionais (horas extras 50% e 100%, adicional noturno, insalubridade, periculosidade, comissões e outros), dependentes, pensão, vale-transporte e outros descontos. O app calcula o INSS e o IRRF com as tabelas de 2026 (incluindo a isenção de IR até R$ 5.000) e mostra o holerite estimado.
- **Autônomo:** quanto você recebe por dia, semana, quinzena ou mês. O app estima a renda do mês e do ano e desconta, se você informar, a contribuição ao INSS/MEI e os custos do trabalho.

## Como o APK é gerado

A cada `push` na branch `main`, o GitHub Actions (`.github/workflows/gerar-apk.yml`) compila o APK e publica uma nova versão em Releases. Também dá para rodar manualmente pela aba **Actions** → **Gerar APK** → **Run workflow**.

Para mudar o app, edite `app/src/main/assets/index.html`: toda a interface e os cálculos estão nesse arquivo.

> A chave de assinatura em `keystore/` serve só para este app pessoal, e a senha está em `app/build.gradle`. Se um dia for publicar na Play Store, gere uma chave nova e guarde-a nos *Secrets* do repositório.
