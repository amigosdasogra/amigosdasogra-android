# Adaptador MAG / Stalker — contrato de implementação

Este documento define o comportamento obrigatório do adaptador; não afirma compatibilidade universal com todos os portais.

## Identidade

- A identidade enviada ao portal é sempre o MAC virtual guardado pela APP.
- Nunca ler nem enviar o MAC físico da interface Wi-Fi/Ethernet do Android.
- Normalizar o MAC em maiúsculas e formato `AA:BB:CC:DD:EE:FF`.
- O MAC usado na autorização do painel tem de ser exatamente o mesmo usado pelo adaptador Stalker.
- Não gerar um MAC diferente por sessão, reinício, atualização ou portal.

## Arquitetura de tráfego

A APP não recebe o endereço upstream do portal nem credenciais do fornecedor. A APP comunica com a API/proxy Amigos da Sogra usando HTTPS e um token curto associado ao MAC autorizado.

O proxy:
1. valida a sessão e o estado atual do MAC em cada pedido;
2. confirma que o MAC tem atribuição ao portal pedido;
3. resolve a configuração privada do portal no servidor;
4. envia o pedido Stalker ao upstream com o MAC virtual no formato exigido pelo portal;
5. devolve à APP apenas a resposta necessária, sem cabeçalhos internos, cookies upstream ou URLs de origem.

## Fluxo Stalker a suportar

O adaptador deverá implementar, conforme a variante do portal de teste:
- handshake e obtenção de token;
- consulta de perfil da STB;
- categorias e lista de canais;
- EPG;
- URL de reprodução e proxy/relay do stream;
- renovação de token e tratamento de expiração.

Portais diferentes podem exigir parâmetros, cookies, tipos de STB e sequências diferentes. Esses detalhes devem ser configuráveis no servidor por portal, nunca codificados como uma suposição universal na APP.

## Requisitos de segurança

- HTTPS entre APP e proxy.
- Não aceitar MAC arbitrário enviado sem sessão válida.
- Não confiar apenas no MAC: validar a sessão criptográfica associada ao dispositivo.
- Não devolver o URL upstream nem credenciais à APP.
- Redigir tokens, cookies e credenciais dos logs.
- Limitar tamanho, duração e concorrência dos pedidos de proxy.
- Ao bloquear/remover um MAC, revogar sessões e impedir novos pedidos de proxy.

## Critério de aceitação

A integração só pode ser considerada funcional quando um portal de teste autorizado confirmar que:
1. reconhece o MAC virtual registado;
2. completa handshake e perfil;
3. devolve canais/EPG;
4. reproduz um stream através do proxy;
5. o endereço upstream e credenciais não aparecem no tráfego da APP.
