# HabitFlow

Demo interativa: https://vitortsouza.github.io/HabitFlow/

Aplicativo Android nativo para acompanhar hábitos de construção e metas de abandono, totalmente offline e com dados apenas no aparelho.

Versão atual: **1.2.1** (versionCode 4)

## Recursos

- **Hoje**: seções deslizáveis **Construir** e **Largar**.
- **Construir**: hábitos diários/semanais, meta de repetições, lembretes, sequência atual e registro com nota e humor.
- **Largar**: metas para abandonar hábitos, contador ao vivo (dias/horas/minutos/segundos), recaídas com nota e data editáveis, registro de vontades sem quebrar a sequência, arquivamento e histórico.
- **Progresso**: percentual do dia, sequência, mapa de constância, últimos 7 dias e insights das metas de abandono (melhor sequência, recaídas e padrão por dia/período).
- **Ajustes**: tema claro/escuro/sistema, lembretes, backup/restauração em JSON, itens arquivados, bloqueio por biometria ou PIN do aparelho e troca do ícone do app.
- **Widget**: lista rolável de hábitos do dia, com marcação direta e suporte a tema claro/escuro.
- **Privacidade**: funciona offline; sincronização opcional via Cloudflare Worker (conta opcional). Sem anúncios ou rastreadores.

## Tecnologias

- Kotlin
- Jetpack Compose + Material 3
- Navigation Compose
- SQLite (`SQLiteOpenHelper`)
- DataStore Preferences
- AlarmManager para lembretes
- RemoteViews/AppWidget para o widget
- Gradle + Android Gradle Plugin 8.5.2

## Requisitos

- JDK 17 ou superior
- Android SDK 35 (compileSdk/targetSdk 35)
- Android 8.0 (API 26) ou superior

## Como compilar

Com o wrapper incluído:

```bash
./gradlew :app:assembleDebug
```

No Windows:

```bat
gradlew.bat :app:assembleDebug
```

No Linux/macOS, se o arquivo não estiver executável após extrair o zip:

```bash
chmod +x gradlew
```

O APK será gerado em:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Também é possível abrir a pasta raiz no Android Studio e sincronizar o projeto.

Se necessário, crie um `local.properties` na raiz com o caminho do SDK:

```properties
sdk.dir=/caminho/para/Android/Sdk
```

## Instalação

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Os pacotes `.zip` gerados também incluem uma cópia instalável em `dist/HabitFlow-1.2.1-debug.apk`. O APK é ignorado pelo Git, então não entra no repositório.

## Estrutura

```text
app/src/main/java/com/opencode/habitflow/
  data/          banco, modelos, repositório e cálculos
  ui/            ViewModel, navegação, tema e telas Compose
  util/          lembretes, notificações, configurações, bloqueio e ícones
  widget/        AppWidget, serviço RemoteViews e atividade de ação
app/src/main/res/  layouts, drawables, ícones e recursos
```

## Backup

O backup em JSON (Ajustes > Exportar backup) inclui hábitos, registros, lembretes, ícones, metas de abandono, recaídas e vontades. A versão atual do formato é 4; versões antigas continuam importáveis.

## Observações

- A troca de ícone do app usa `activity-alias`; alguns launchers podem levar alguns segundos ou exigir a recriação do atalho.
- O bloqueio usa biometria quando disponível e sempre oferece o PIN/padrão/senha do aparelho como alternativa.
- Com o bloqueio ativo, o conteúdo do app fica protegido contra capturas de tela (`FLAG_SECURE`).
- Metas de abandono não aparecem no widget por decisão de escopo.
