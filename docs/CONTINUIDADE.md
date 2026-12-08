# HabitFlow - Continuidade

Versao: 1.2.1 (versionCode 4)

## Sync (opcional)
- Backend: sync-api/ (Cloudflare Worker + D1 + R2), URL https://habitflow-sync.sky-rel-9ae.workers.dev
- Android: SyncActivity (Ajustes -> Sincronizacao), SyncManager em sync/SyncManager.kt
- Sync automatico semanal via AlarmManager (SyncScheduler/SyncReceiver); agendado no login/registro, boot e abertura do app quando configurado
- Prefs: serverUrl, email, token, userId, lastSyncAt (SharedPreferences "sync_prefs")
- Merge LWW por updatedAt; tombstones em sync_tombstones.

## Reordenacao manual
- Campo order: Long no modelo (persistido em coluna sortOrder, JSON "order")
- Metodos moveHabitUp/Down/ToTop/ToBottom no repository e ViewModel
- Menu nos cards de habitos (TodayScreen) com ▲▼⤒⤓

## DB
- habitflow.db versao 4 (updatedAt em 6 tabelas + sync_tombstones)

## Build
- ./gradlew assembleDebug
- APK: app/build/outputs/apk/debug/app-debug.apk
- Instalado em RQCW905T8LY
