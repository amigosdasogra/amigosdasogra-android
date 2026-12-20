# Amigos da Sogra TV — API de autorização (protótipo)

Este serviço é um protótipo isolado. **Não está publicado, não cria DNS e não altera o VPS.**

## O que já faz
- Registo administrativo prévio de MACs virtuais.
- Estados `PENDING`, `ACTIVE`, `BLOCKED` e `EXPIRED`.
- O administrador regista apenas o MAC e o estado; não precisa de copiar a chave pública.\n- Na primeira autenticação autorizada, a API associa automaticamente a chave pública do Android Keystore ao MAC. A chave privada nunca sai do dispositivo.
- Desafio aleatório de utilização única, validade curta e assinatura RSA-SHA256.
- Sessão opaca com token aleatório, guardando apenas o hash no SQLite.
- Associação administrativa de dispositivos a referências de portais.
- Configuração do cliente devolve apenas referências e nomes dos portais; **não devolve URLs, utilizadores ou passwords dos portais**.

## Limites deliberados
Esta versão não é ainda um painel gráfico, não faz proxy de streams e não transporta credenciais de portais. Não implementar um portal real até definir o serviço de proxy/entrega segura e testar o fluxo completo. MAC é identificador, não prova de identidade: a autenticação usa a chave privada no Android Keystore.

## Executar localmente
Requer Python 3.11+.

```bash
cd server
python -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
export ADMIN_API_TOKEN="$(python -c 'import secrets; print(secrets.token_urlsafe(48))')"
export TV_API_DB="$PWD/tv-api.sqlite3"
uvicorn app:app --host 127.0.0.1 --port 8300
```

A API administrativa exige `Authorization: Bearer $ADMIN_API_TOKEN`. Não usar um token de exemplo nem expor a API diretamente à Internet. Em produção, colocar atrás de HTTPS, guardar o token num gestor de segredos, aplicar rate limiting, auditoria e backups.

## Fluxo do dispositivo
1. O administrador regista MAC + chave pública e atribui o estado.
2. A app envia MAC + chave pública para `POST /v1/device/challenge`.
3. A app assina o desafio com a chave privada do Android Keystore.
4. A app envia a assinatura para `POST /v1/device/login`.
5. Só dispositivos ACTIVE recebem sessão.
6. `GET /v1/device/config` exige sessão válida e devolve referências de portais, sem segredos.

## Rotas administrativas
- `POST /admin/devices`
- `GET /admin/devices`
- `PATCH /admin/devices/{mac}`
- `POST /admin/portals`
- `PUT /admin/devices/{mac}/portals`

## Rotas do dispositivo
- `POST /v1/device/challenge`
- `POST /v1/device/login`
- `GET /v1/device/config`
- `POST /v1/device/logout`

A base de dados SQLite é adequada apenas para protótipo/local. Antes de produção será necessário rever concorrência, migrações, retenção, monitorização, rate limiting e segurança operacional.
