# FocusBlock

App Android simples para bloquear Instagram e X/Twitter no celular.

## Como funciona

O app usa duas camadas:

- **VPN local de DNS**: cria uma VPN no próprio aparelho e bloqueia consultas DNS para domínios do Instagram e X/Twitter.
- **Acessibilidade para Chrome**: opcionalmente observa a barra de endereço do Chrome e manda o aparelho para a tela inicial quando uma URL bloqueada aparece.

Domínios bloqueados no MVP:

- `instagram.com`
- `cdninstagram.com`
- `ig.me`
- `threads.net`
- `x.com`
- `twitter.com`
- `t.co`
- `twimg.com`
- `tweetdeck.com`

## Como compilar

1. Abra esta pasta no Android Studio.
2. Espere o Gradle sincronizar.
3. Conecte seu celular Android com depuração USB ativada.
4. Rode o app pelo Android Studio.

## Gerar APK sem Android Studio

Se seu computador nao aguenta Android Studio, use o GitHub Actions:

1. Crie um repositorio no GitHub.
2. Envie todos os arquivos deste projeto para o repositorio.
3. Abra a aba **Actions**.
4. Entre no workflow **Build APK**.
5. Clique em **Run workflow**.
6. Quando terminar, baixe o artefato **FocusBlock-debug-apk**.
7. Dentro do ZIP baixado estara o arquivo `app-debug.apk`.

Esse APK pode ser passado direto para o celular e instalado.

Para gerar um APK instalável, use no Android Studio:

1. **Build**
2. **Build Bundle(s) / APK(s)**
3. **Build APK(s)**

O APK gerado fica em:

`app/build/outputs/apk/debug/app-debug.apk`

Depois da primeira sincronização pelo Android Studio, você também pode rodar:

```powershell
.\build-apk.ps1
```

O script copia o APK para:

`dist/FocusBlock-debug.apk`

## Como usar no celular

1. Abra o FocusBlock.
2. Toque em **Ativar bloqueio VPN** e aceite a permissão de VPN.
3. Toque em **Ativar bloqueio do Chrome**.
4. Nas configurações de Acessibilidade, ative **FocusBlock Chrome Blocker**.

Depois de reiniciar o celular, abra o app e ative a VPN novamente.

## Observações importantes

O bloqueio por DNS é leve e eficiente, mas alguns navegadores podem usar DNS seguro próprio. Por isso o serviço de Acessibilidade ajuda especificamente no Chrome, fechando o navegador quando ele mostra uma URL bloqueada.

Este app foi pensado para uso pessoal. Ele não coleta dados, não envia histórico para servidor e não tem backend.
