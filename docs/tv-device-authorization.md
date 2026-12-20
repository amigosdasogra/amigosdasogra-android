# Amigos da Sogra TV — Protocolo de autorização

Estado: especificação inicial para implementação e testes isolados. Não ligado a qualquer serviço de produção.

## 1. Identidade MAC da aplicação\n\nO MAC virtual é a identidade principal da aplicação perante o sistema Stalker/Ministra, à semelhança de uma MAG Box. A aplicação deve enviar sempre esse MAC nos pedidos do protocolo Stalker (por exemplo, no cabeçalho/cookie `mac` exigido pelo portal), nunca o MAC físico do Android. O mesmo MAC é o que o administrador regista e autoriza no painel.\n\nO endereço do portal e as credenciais upstream devem ficar no servidor/proxy controlado pelo administrador; a APP comunica com a API Amigos da Sogra, que valida o MAC e encaminha apenas os pedidos autorizados para o portal atribuído. Assim o URL real do portal não precisa de ser distribuído à APP.\n\n## 1.1. Identidade criptográfica complementar

Na primeira execução, a aplicação cria:
- MAC virtual aleatório, localmente administrado e unicast, persistido em SharedPreferences.
- Par de chaves criptográficas exclusivo do dispositivo, gerado no Android Keystore (preferencialmente hardware-backed quando disponível).
- A chave privada nunca sai do dispositivo. O painel guarda apenas a chave pública.

O MAC é um identificador visível e copiável, não é uma credencial secreta nem prova suficiente de identidade.

## 2. Fluxo de login

1. A aplicação envia MAC virtual, chave pública e versão da aplicação por HTTPS.
2. O servidor responde com um desafio aleatório de curta duração.
3. A aplicação assina o desafio com a chave privada do Android Keystore.
4. O servidor valida a assinatura e consulta o estado administrativo do MAC.
5. Se autorizado, emite token de sessão de curta duração e devolve apenas a configuração necessária ao cliente.
6. Se desconhecido, bloqueado ou expirado, não emite sessão e mostra o estado adequado.

Estados previstos: PENDING, ACTIVE, BLOCKED, EXPIRED.

## 3. Endpoints propostos

Base: `https://api-tv.amigosdasogra.pt/v1` (domínio proposto; não criar DNS nem publicar até aprovação e implementação).

- `POST /device/challenge`: recebe MAC, chave pública e versão; devolve nonce e validade.
- `POST /device/login`: recebe MAC, nonce e assinatura; valida autorização e devolve token.
- `GET /device/config`: devolve configuração autorizada usando token.
- `POST /device/pairing`: cria pedido de associação QR temporário para dispositivo autenticado.
- `POST /device/recovery`: inicia recuperação por código temporário, sujeita a aprovação administrativa.

Todos os endpoints exigem HTTPS. Respostas não devem revelar se um MAC existe a utilizadores não autenticados; mensagens públicas genéricas evitam enumeração.

## 4. QR Code e recuperação

- QR de associação só é criado depois de login autorizado.
- O QR contém apenas um identificador aleatório de utilização única, expiração curta e dados mínimos de associação; nunca contém URL de portal, password, token permanente ou chave privada.
- O painel valida e consome o código uma única vez.
- Recuperação numa Box nova cria sempre nova identidade e novo par de chaves. O administrador decide se revoga a Box antiga.
- Não copiar MAC nem chave privada entre dispositivos.

## 5. Painel administrativo

Funções mínimas:
- Registar MAC virtual (sem exigir chave pública manual) e atribuir cliente/portais.\n- Gerir os endereços e credenciais reais dos portais apenas no servidor, fora da APP.
- Aprovar, bloquear, expirar e revogar dispositivos.
- Consultar última ligação, versão da aplicação e histórico de eventos de segurança.
- Gerar associação/recuperação temporária.
- Gerir sessões e revogá-las.

Apenas administradores autenticados podem alterar autorizações. Registar auditoria de alterações.

## 6. Privacidade e limites

- Não guardar passwords de portais na aplicação se o servidor puder fornecer configuração temporária.
- Não incluir credenciais em QR Codes ou logs.
- MAC virtual pode ser copiado; a chave privada no Keystore acrescenta prova de posse, mas não impede todos os ataques em dispositivos comprometidos.
- Aplicações externas não podem ser forçadas a respeitar esta autorização, a menos que o acesso passe por um serviço de validação/proxy controlado pelo painel.
- Definir retenção mínima de logs e política de privacidade antes de disponibilizar a utilizadores.

## 7. Compatibilidade Stalker/Ministra\n\nA camada de portal deverá implementar o fluxo MAG/Stalker compatível com o portal configurado: handshake e token, perfil da STB, categorias, canais, EPG e pedidos de stream. O MAC virtual deve acompanhar cada pedido exatamente no formato esperado pelo portal. Não assumir que todos os portais têm as mesmas extensões ou exigências; validar com um portal de teste autorizado antes de fechar a implementação.\n\n## 8. Ambiente de testes

Usar serviço, base de dados, domínio e credenciais exclusivos de teste. Não alterar Caddy, DNS, WordPress, NETV, Nextcloud, WireGuard ou serviços atuais. Só avançar para VPS depois de rever esta especificação e preparar backup e plano de reversão.
