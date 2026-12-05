# Guia de desenvolvimento

Como rodar o backend e o app na sua máquina, testar no emulador e resolver os problemas mais comuns.

## Requisitos

- JDK 17
- PostgreSQL (testado com a versão 15)
- Android SDK com um emulador (AVD) de API 26 ou superior. O build baixa a plataforma 36 sozinho
- Para o Health Connect no emulador, use uma imagem **Google Play** de API 34 ou superior

## 1. Banco de dados

Crie o banco `training`. As tabelas são criadas pelo Hibernate quando o backend sobe.

```powershell
& "C:\Program Files\PostgreSQL\15\bin\psql.exe" -h localhost -U postgres -c "CREATE DATABASE training;"
```

## 2. Backend

```bash
cd backend
cp .env.example .env      # preencha DB_PASSWORD e JWT_SECRET
```

Para gerar o `JWT_SECRET`:

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(48))   # PowerShell
```

```bash
openssl rand -base64 48                                                                 # Git Bash / Linux / macOS
```

O Spring não lê o `.env`, então exporte as variáveis e suba:

```bash
# Git Bash / Linux / macOS
set -a; . <(tr -d '\r' < .env); set +a
./mvnw spring-boot:run
```

O backend fica em `http://localhost:8080/graphql`. Com `GRAPHIQL_ENABLED=true`, a interface de testes fica em `http://localhost:8080/graphiql`.

Para conferir rapidamente se a API está no ar:

```bash
curl -s -X POST http://localhost:8080/graphql \
  -H 'Content-Type: application/json' \
  -d '{"query":"{ workouts { id } }"}'
# esperado: erro com "classification": "UNAUTHORIZED" (a API está no ar e exige login)
```

## 3. App Android

```bash
cd android
./gradlew assembleDebug                                      # APK em app/build/outputs/apk/debug/
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

- **Emulador:** a URL padrão `http://10.0.2.2:8080/graphql` já aponta para o backend da sua máquina.
- **Aparelho físico** (na mesma rede Wi-Fi):
  `./gradlew assembleDebug -PdrewSpeedDebugApiUrl=http://<ip-da-máquina>:8080/graphql`
- **Release:** `./gradlew assembleRelease -PdrewSpeedReleaseApiUrl=https://api.exemplo.com/graphql` (HTTPS obrigatório)

Para abrir no Android Studio, use a pasta `android/`, não a raiz do repositório.

## 4. Roteiro de teste manual

| # | Passo | Esperado |
| --- | --- | --- |
| 1 | Abrir o app sem sessão | Tela de login |
| 2 | Login com senha errada | "E-mail ou senha inválidos. Tente novamente." |
| 3 | Cadastrar com e-mail já usado | "Este e-mail já está cadastrado." |
| 4 | Cadastrar com e-mail novo | Entra direto em "Meus Treinos" |
| 5 | Botão **+**, preencher e salvar | O treino aparece na lista |
| 6 | Tocar no card, mudar a duração e salvar | A lista mostra o novo valor |
| 7 | Tocar no card → Excluir → confirmar | O treino some |
| 8 | Fechar o app à força e reabrir | Continua logado |
| 9 | Banner → Conectar → permitir | O banner some. Um treino novo aparece em Health Connect → Data and access → **Training plans** |
| 10 | Agendar um treino para daqui a 1–2 minutos, esperar ele passar, puxar a lista para atualizar e tocar no 🐞 (só no debug) → permitir | O treino em "Anteriores" ganha o selo "Concluído · X km em Y min", que continua depois de reabrir o app |
| 11 | Sair e reabrir o app | Tela de login |

## 5. Testes automatizados

```bash
cd backend && ./mvnw test                                        # 22 testes, H2 em memória
cd android && ./gradlew test ktlintCheck :app:lintDebug :data:lintDebug
```

Para corrigir a formatação: `./gradlew ktlintFormat`.

## CI (GitHub Actions)

| Workflow | Quando roda | O que faz |
| --- | --- | --- |
| `.github/workflows/backend.yml` | Mudanças em `backend/**` | `./mvnw -B test` |
| `.github/workflows/android.yml` | Mudanças em `android/**` **ou no schema GraphQL** | ktlint, lint, testes, `assembleDebug`. Publica o APK como artefato `drew-speed-debug` (e os relatórios, se falhar) |

## Problemas comuns no Windows

| Sintoma | Causa | Solução |
| --- | --- | --- |
| O AGP recusa o caminho do projeto | Pasta com acento (por exemplo `Área de Trabalho`) | `subst R: "C:\caminho\drew-runner-kotlin"` e rode o Gradle em `R:\android`. O `subst` some ao reiniciar |
| Gradle: "could not resolve plugin artifact" | Antivírus com inspeção HTTPS (por exemplo o AVG) e o Java sem confiar no certificado dele | `./gradlew -Djavax.net.ssl.trustStoreType=Windows-ROOT ...` |
| `git push`: "unable to get local issuer certificate" | Mesma causa | `git -c http.sslBackend=schannel push` |
| `local.properties` não acha o SDK | Barras sem escape | `sdk.dir=C\:\\Android\\Sdk` |
| O emulador fecha sozinho | Pouca memória com Gradle, Spring e emulador ao mesmo tempo | Suba um de cada vez e feche programas pesados |

## Automação com adb (opcional)

Dicas para quem for automatizar o teste no emulador:

- `adb shell input text` rápido demais embaralha os campos do Compose. Digite em blocos curtos, com uma pausa entre eles.
- Desligue a escrita por caneta do Gboard: `adb shell settings put secure stylus_handwriting_enabled 0`.
- `KEYCODE_BACK` com o teclado já fechado sai da tela. Toque nos botões direto.
