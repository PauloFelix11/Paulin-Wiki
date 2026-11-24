# PaulinWiki

Enciclopédia pessoal estilo Fandom para Android: Pessoas, Lugares e Mídias.

- Design: `docs/superpowers/specs/2026-11-24-paulinwiki-design.md`
- Plano: `docs/superpowers/plans/2026-11-24-paulinwiki.md`

## Compilar

Requer JDK 17+ e Android SDK (platform `android-37.2`, build-tools 37).

```bash
echo "sdk.dir=/caminho/para/android-sdk" > local.properties
./gradlew :app:testDebugUnitTest      # testes (JVM + Robolectric)
./gradlew :app:recordRoborazziDebug   # capturas de tela em app/build/outputs/roborazzi/
./gradlew :app:assembleRelease        # APK em app/build/outputs/apk/release/
```

## Assinatura

A chave de assinatura fica em `keystore/` (com as senhas em `keystore/keystore.properties`).
**Não perca esses arquivos:** sem a mesma chave, versões novas do app não instalam por cima da
anterior.
