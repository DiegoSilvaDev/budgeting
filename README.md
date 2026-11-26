# Budgeting — Assistente Financeiro Multimodal com Spring AI

Aplicação backend desenvolvida em **Java 25** e **Spring Boot 4.2** para registro e consulta de transações financeiras por meio de **comandos de voz** ou **API REST**. O sistema combina transcrição de áudio (**OpenAI Whisper**), raciocínio com chamada de ferramentas (**GPT-4o-mini + Spring AI `@Tool`**) e síntese de voz (**GPT-4o-mini-tts**) sobre uma estrutura inspirada em **Clean Architecture**.

## Arquitetura e Fluxo de Funcionamento

O projeto separa as regras de negócio da infraestrutura (persistência JPA e adaptadores HTTP/IA):

```text
br.com.ia.budgeting
├── domain                        # Entidades, Value Objects, Enums e Portas (interfaces)
│   ├── Category.java             # GROCERIES, PHARMA, AUTO, PERSONAL_CARE, FOOD, LEISURE, OTHER
│   ├── Transaction.java          # Entidade de domínio (valores armazenados em centavos)
│   ├── TransactionId.java        # Identificador único baseado em UUID
│   └── TransactionRepository.java
├── application                   # Casos de Uso e DTOs internos (expostos como @Tool para IA)
│   ├── input/
│   │   └── PersistTransactionInput.java
│   ├── output/
│   │   └── TransactionOutput.java
│   ├── PersistTransactionUseCase.java        # @Tool("persist-transaction")
│   └── ListTransactionsByCategoryUseCase.java # @Tool("list-transaction-by-category")
└── infrastructure.persistence    # Adaptadores de entrada (REST/IA) e saída (MySQL/JPA)
    ├── entity/
    │   └── TransactionEntity.java
    ├── repository/
    │   ├── JpaTransactionRepository.java
    │   └── TransactionEntityRepository.java
    └── http/
        ├── TransactionController.java
        ├── request/TransactionRequest.java
        └── response/TransactionResponse.java
```

### Pipeline Multimodal (`POST /transactions/ai`)

```mermaid
flowchart LR
    A[Áudio .ogg / .mp3] --> B[Whisper STT]
    B --> C[ChatClient + GPT-4o-mini]
    C <--> D["@Tool Use Cases"]
    D <--> E[(MySQL 9.6)]
    C --> F[OpenAI TTS]
    F --> G[Resposta audio.mp3]
```

1. **Entrada de Áudio:** O usuário envia um arquivo de áudio em português brasileiro (ex.: *"No cabeleireiro o corte avulso está 60 reais"*).
2. **Transcrição (STT):** O `TranscriptionModel` (`whisper-1`, `language=pt`, `temperature=0`) converte o áudio em texto guiado por prompt de domínio financeiro.
3. **Orquestração e Tool Calling:** O `ChatClient` (`gpt-4o-mini`) interpreta a intenção do usuário com base no `prompts/system-message.st` e invoca automaticamente os casos de uso anotados com `@Tool`:
    - `persist-transaction` para extrair descrição, valor em centavos e categoria e salvar no banco;
    - `list-transaction-by-category` para consultar gastos registrados por categoria.
4. **Síntese de Voz (TTS):** A resposta textual gerada pelo modelo é convertida em áudio MP3 via `TextToSpeechModel` (`gpt-4o-mini-tts`, voz `nova`, velocidade `1.2`) e devolvida como anexo (`audio.mp3`).

## Decisões Técnicas

- **Precisão Monetária:** Valores financeiros são armazenados como `long` (em centavos) no domínio e no banco de dados para evitar problemas de ponto flutuante, sendo convertidos para reais com `BigDecimal.valueOf(amount, 2)` na camada de saída (`TransactionOutput`).
- **Identificadores Únicos:** Cada transação recebe um `TransactionId` baseado em `UUID`, persistido pelo Hibernate como `BINARY(16)` no MySQL.
- **Desacoplamento via `@Tool`:** Os próprios casos de uso da camada `application` são expostos como ferramentas do Spring AI, garantindo que tanto as requisições REST tradicionais quanto os comandos de voz executem exatamente as mesmas regras de negócio.

## Stack Tecnológica

- **Linguagem:** Java 25
- **Framework:** Spring Boot 4.2.0 (Web, Data JPA, Docker Compose Support)
- **Inteligência Artificial:** Spring AI `2.0.0-M4` (`spring-ai-starter-model-openai`)
    - Chat / Tool Calling: `gpt-4o-mini`
    - Speech-to-Text: `whisper-1`
    - Text-to-Speech: `gpt-4o-mini-tts`
- **Banco de Dados:** MySQL 9.6 (via Docker Compose)
- **Utilitários & Testes:** Lombok, JUnit 5, AssertJ, Postman

## Pré-requisitos

- **JDK 25** instalado e configurado
- **Docker** e **Docker Compose** em execução
- Uma chave de API válida da **OpenAI** (`OPENAI_API_KEY`)
- **Postman** (ou outro cliente HTTP com suporte a `multipart/form-data` e reprodução de áudio) para testar as requisições manualmente

## Configuração e Execução

### 1. Configure a variável de ambiente da OpenAI

No Windows (PowerShell):

```powershell
$env:OPENAI_API_KEY="sk-sua-chave-aqui"
```

No Linux/macOS:

```bash
export OPENAI_API_KEY="sk-sua-chave-aqui"
```

*(Alternativamente, defina `OPENAI_API_KEY=sk-...` nas **Environment Variables** da configuração de execução do IntelliJ IDEA.)*

### 2. Suba a aplicação

Graças ao `spring-boot-docker-compose`, ao iniciar a aplicação o Spring Boot sobe automaticamente o container do **MySQL 9.6** definido em `compose.yml` (porta `3307:3306`, banco `transaction`) e cria o schema via Hibernate.

```bash
./gradlew bootRun
```

> **Nota:** Caso utilize `healthcheck` no `compose.yml`, certifique-se de incluir o host `localhost` no comando: `["CMD", "mysqladmin", "ping", "-h", "localhost", "-uapp", "-papp"]`.

## Endpoints da API

### Transações e Assistente de Voz (`/transactions`)

| Método | Rota | Descrição | Corpo / Parâmetros | Resposta |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/transactions` | Cadastra uma transação manualmente (valor em centavos) | JSON: `{"description": "Corte de cabelo", "category": "PERSONAL_CARE", "amount": 6000}` | `201 Created` (`TransactionResponse` com `amount` convertido para reais) |
| `GET` | `/transactions/{category}` | Lista transações filtradas por categoria | Path param: `GROCERIES`, `PHARMA`, `AUTO`, `PERSONAL_CARE`, `FOOD`, `LEISURE` ou `OTHER` | `200 OK` (Lista de `TransactionResponse`) |
| `POST` | `/transactions/ai` | Processa comando de voz, executa `@Tool` no banco e responde em áudio | `multipart/form-data` com campo `file` (áudio) | `200 OK` (`audio/mp3` - `audio.mp3`) |

### Endpoints Auxiliares de IA (`/api`)

| Método | Rota | Descrição | Entrada | Saída |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/transcribe` | Transcreve um arquivo de áudio para texto via Whisper | `multipart/form-data` (`file`) | Texto transcrito (`String`) |
| `POST` | `/api/sinthesize` | Converte texto em áudio MP3 via OpenAI TTS | JSON: `{"text": "Mensagem"}` | Arquivo `audio/mp3` |
| `GET` | `/api/chat` | Envia um prompt simples utilizando `ChatClient` | Query param: `?prompt=...` | Resposta em texto (`String`) |
| `GET` | `/api/chat-model` | Envia um prompt direto ao `OpenAiChatModel` | Query param: `?prompt=...` | Resposta em texto (`String`) |

## Testes no Postman e Amostras de Áudio

Os testes manuais de requisições HTTP foram validados utilizando o **Postman**. Para facilitar os testes de transcrição e do fluxo completo de voz (`/transactions/ai` e `/api/transcribe`), o repositório já inclui arquivos de áudio reais em `src/test/resources/audio/`:

| Arquivo | Conteúdo do Áudio | Categoria Esperada |
| :--- | :--- | :--- |
| `1.ogg` | *"Fui na padaria, comprei três pães, comi um pão na chapa, tomei um café com leite e gastei 34 reais."* | `FOOD` / `GROCERIES` |
| `2.ogg` | *"Fui ao mercado hoje e gastei 85 reais."* | `GROCERIES` |
| `3.ogg` | *"Fui ao restaurante com minha namorada, pedimos uma entrada e um prato principal e a conta ficou em 240 reais."* | `FOOD` |
| `4.ogg` | *"No cabeleireiro o corte avulso está 60 reais."* | `PERSONAL_CARE` |
| `5.ogg` | *"Gastei 90 reais com remédios hoje na farmácia."* | `PHARMA` |

### Como testar o fluxo de voz no Postman

1. Crie uma requisição **`POST`** para `http://localhost:8080/transactions/ai`.
2. Na aba **Body**, selecione **`form-data`**.
3. Adicione a chave **`file`**, altere o tipo do campo de `Text` para **`File`** e selecione um dos áudios em `src/test/resources/audio/` (por exemplo, `4.ogg`).
4. Clique em **Send** — o Postman exibirá o player de áudio embutido com a resposta falada (`audio.mp3`) confirmando o registro da transação no banco.

## Testes Automatizados (Integração)

Além dos testes via Postman, o projeto possui testes de integração com JUnit 5 para validar os modelos de transcrição (`OpenAiTranscriptionModelIT` utilizando `@CsvSource` sobre os arquivos `.ogg` em `src/test/resources/audio/`) e síntese de fala (`OpenAiSpeechModelIT`), condicionados à presença da variável `OPENAI_API_KEY` (`@EnabledIfEnvironmentVariable`):

```bash
./gradlew test
```