#!/usr/bin/env python3
"""Assinador do canal de atualizacao do Gasparzinho (o latest.json da release).

O que este arquivo faz
======================
Mede o pacote Android da release, confere as regras do proprio aplicativo antes
de assinar, monta o payload canonico que o canal usa, assina esses mesmos bytes
com Ed25519 e grava o envelope {"payload": "...", "signature": "...", ...} -- a
forma que o gateway devolve e que o ManifestoDoCanal do app confere. As regras
moram em src/main/java/br/com/caracore/pdv/sms/ManifestoDoCanal.java,
PortaoDeHost.java e Ed25519Puro.java, e este assinador le os constantes delas
na arvore em vez de copia-las: appId, canal, nome do pacote, teto do corpo,
hosts aceitos e a chave publica embutida nao podem divergir do que o celular
roda. O numero da versao tambem vem do build.gradle.

O que este arquivo nunca faz
============================
Nao imprime, nao registra em log, nao grava em arquivo nenhum e nao repassa a
linha de comando o conteudo da chave privada. A chave entra so pelo caminho: o
openssl le o arquivo e devolve a publica e a assinatura. Nenhum byte privado
atravessa este codigo, e nada do que for impresso aqui sai dos caminhos,
formatos e publicas.

De onde vem a chave
===================
1. --chave <caminho>
2. variavel de ambiente GASPARZINHO_CHANNEL_KEY_PATH
3. padrao da casa: E:\\CC_KEYS\\gasparzinho\\gasparzinho-channel.pem

Se a chave nao existir, se o openssl nao le o formato, ou se a privada nao gerar
a publica embutida no app (ManifestoDoCanal.CHAVE_PUBLICA_HEX), o assinador para
com codigo 2 sem gravar nada: o canal segue sem anuncio, e para o aplicativo
ausencia nao e erro (ClienteDeCanal.Estado.RECUSADO so vai para o log).

Codigos de saida
================
0  gravou o manifesto e o verificador do app aceitou os bytes
1  contrato ou conteudo errado (pacote, payload, campos do manifesto)
2  uso errado, openssl ausente, chave indisponivel ou chave que nao e a da casa

Passos intermediarios
=====================
Payload, assinatura, publica da casa, o conferidor Java e as classes do canal
ficam em <raiz>/build/canal/, pasta que o .gitignore barra. O unico arquivo que
interessar levar para a release e o --saida.

Como conferir sem assinar
=========================
--conferir <arquivo> roda o verificador do app sobre um manifesto ja gravado e
sai 0 quando o celular aceitaria e 1 quando ele recusaria. E o caminho curto das
provas de variante: assinar com um par de branco e conferir com a mesma publica
(aceita) e depois com o pin da arvore (recusa).

Nota de casa
============
Este assinador produz o pacote android-apk. O manifesto do canal e o mesmo
arquivo que o computador do Gaspar le (gaspar/updates.py em caracore-mascote,
assinado por tools/gaspar_channel.py): o appId e "gaspar", nao "gasparzinho", e
o endereco e /releases/gaspar/latest.json. Trocar o appId aqui quebraria o
desktop, o gateway e o manifesto ja publicado, por isso o valor vem da arvore.

Por isso o --mesclar existe: sem ele o arquivo sairia somente com o pacote do
celular e apagaria os assets do computador (windows-setup, linux-deb). E
publicar e pedido a parte; esta oficina nao publica nada.
"""

import argparse
import base64
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from datetime import datetime
from pathlib import Path

CANAL = "stable"
DIGITOS_SHA256 = 64
HEX_MINUSCULO = frozenset("0123456789abcdef")

VARIAVEL_DA_CHAVE = "GASPARZINHO_CHANNEL_KEY_PATH"
CAMINHO_PADRAO_DA_CHAVE = "E:\\CC_KEYS\\gasparzinho\\gasparzinho-channel.pem"
PREFIXO_DA_ETIQUETA = "android-v"
KEY_ID_PADRAO = "gaspar-2026-11"

SAIDA_GRAVOU = 0
SAIDA_CONTRATO = 1
SAIDA_USO = 2

RAIZ = Path(__file__).resolve().parent.parent
PACOTE_APP = RAIZ / "src" / "main" / "java" / "br" / "com" / "caracore" / "pdv" / "sms"
FONTE_MANIFESTO = PACOTE_APP / "ManifestoDoCanal.java"
FONTE_PORTAO = PACOTE_APP / "PortaoDeHost.java"
FONTE_GRADLE = RAIZ / "build.gradle"
PASSOS = RAIZ / "build" / "canal"

# O que o ManifestoDoCanal.analisar precisa para compilar: nada de Android aqui,
# entao a conferencia de ponta a ponta roda na maquina, sem celular nem Gradle.
FONTES_DO_CANAL = ("B64.java", "Ed25519Puro.java", "PortaoDeHost.java", "ManifestoDoCanal.java")

# Conferidor de ultima maos: o verificador do app de verdade sobre os bytes que
# viraram o arquivo. Gerado em build/ (ignorado). Com um hexadecimal na segunda
# posicao ele usa a sobrecarga package-private analisar(corpo, base64, chave),
# que e o caminho das provas de variante; sem ele, confere com o pin da arvore.
CONFERIDOR = """package br.com.caracore.pdv.sms;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Locale;

public class ConferidorDoCanal {
    public static void main(String[] args) throws Exception {
        byte[] corpo = Files.readAllBytes(Paths.get(args[0]));
        String texto = new String(corpo, StandardCharsets.UTF_8);
        B64 base64 = new B64() {
            public String codificar(byte[] dados) {
                return Base64.getEncoder().encodeToString(dados);
            }
            public byte[] decodificar(String valor) {
                return Base64.getDecoder().decode(valor);
            }
        };
        byte[] chave = null;
        if (args.length > 1 && !args[1].isEmpty()) {
            chave = ManifestoDoCanal.decodificarHex(args[1]);
        }
        try {
            ManifestoDoCanal.Anuncio anuncio = (chave == null)
                    ? ManifestoDoCanal.analisar(texto, base64)
                    : ManifestoDoCanal.analisar(texto, base64, chave);
            System.out.println("[ok] o verificador do app aceitou o manifesto");
            System.out.println("     versao=" + anuncio.versao
                    + " obrigatoria=" + anuncio.obrigatoria
                    + " piso=" + anuncio.piso + " chaveId=" + anuncio.chaveId);
            if (anuncio.pacote == null) {
                System.out.println("     pacote=SEM_PACOTE (o canal ainda nao anuncia apk)");
            } else {
                System.out.println(String.format(Locale.US,
                        "     pacote version_code=%d version_name=%s bytes=%d",
                        anuncio.pacote.codigo, anuncio.pacote.nome, anuncio.pacote.bytes));
                System.out.println("     sha256=" + anuncio.pacote.sha256);
                System.out.println("     url=" + anuncio.pacote.url);
            }
        } catch (ManifestoDoCanal.Falha recusa) {
            System.out.println("[RECUSADO] motivo = " + recusa.getMessage());
            System.exit(1);
        }
    }
}
"""


class Parada(Exception):
    """Parada com codigo de saida proprio; a mensagem ja foi impressa."""

    def __init__(self, codigo):
        super().__init__("codigo %d" % codigo)
        self.codigo = codigo


def falhar(codigo, mensagem):
    print("[FALHA] " + mensagem)
    raise Parada(codigo)


# --------------------------------------------------------------------- arvore


def _ler_texto(caminho):
    if not caminho.is_file():
        falhar(SAIDA_USO, "nao achei %s para ler o contrato do app" % caminho)
    return caminho.read_text(encoding="utf-8", errors="replace")


def constante_string(texto, nome, fonte):
    """Uma String constante do Java: "..." ou '...'."""
    achado = re.search(r'\b%s\s*=\s*(["\'])(.*?)\1' % re.escape(nome), texto)
    if not achado:
        falhar(SAIDA_USO, "a constante %s nao esta em %s" % (nome, fonte))
    return achado.group(2)


def constante_inteira_java(texto, nome, fonte):
    """Um int constante do Java, inclusive na forma 64 * 1024."""
    achado = re.search(r'\b%s\s*=\s*([0-9*\s]+?)\s*;' % re.escape(nome), texto)
    if not achado:
        falhar(SAIDA_USO, "a constante %s nao esta em %s" % (nome, fonte))
    expressao = achado.group(1)
    if not re.fullmatch(r"[0-9*\s]+", expressao):
        falhar(SAIDA_USO, "a constante %s em %s nao e um inteiro simples: %r" % (nome, fonte, expressao))
    total = 1
    for parte in expressao.split("*"):
        parte = parte.strip()
        if not parte.isdigit():
            falhar(SAIDA_USO, "a constante %s em %s tem um termo que nao e numero: %r"
                   % (nome, fonte, parte))
        total *= int(parte)
    return total


def lista_java(texto, nome, fonte):
    """Um String[] constante do Java: {"a", "b"}."""
    achado = re.search(r'\b%s\s*=\s*\{([^}]*)\}' % re.escape(nome), texto)
    if not achado:
        falhar(SAIDA_USO, "a lista %s nao esta em %s" % (nome, fonte))
    valores = re.findall(r'"([^"]*)"', achado.group(1))
    if not valores:
        falhar(SAIDA_USO, "a lista %s em %s esta vazia" % (nome, fonte))
    return tuple(valores)


def contrato_da_arvore():
    """O que o celular exige, lido do codigo que ele roda."""
    manifesto = _ler_texto(FONTE_MANIFESTO)
    portao = _ler_texto(FONTE_PORTAO)
    chave = constante_string(manifesto, "CHAVE_PUBLICA_HEX", FONTE_MANIFESTO)
    if not re.fullmatch(r"[0-9a-fA-F]{64}", chave):
        falhar(SAIDA_USO, "CHAVE_PUBLICA_HEX em %s nao tem 64 digitos hexadecimais" % FONTE_MANIFESTO)
    return {
        "appId": constante_string(manifesto, "APP_ID", FONTE_MANIFESTO),
        "canal": constante_string(manifesto, "CANAL", FONTE_MANIFESTO),
        "asset": constante_string(manifesto, "ASSET", FONTE_MANIFESTO),
        "limite": constante_inteira_java(manifesto, "LIMITE_BYTES", FONTE_MANIFESTO),
        "chaveHex": chave.lower(),
        "hostsCanal": lista_java(portao, "CANAL", FONTE_PORTAO),
        "repoDaCasa": constante_string(portao, "REPO_DA_CASA", FONTE_PORTAO),
        "hostsArquivo": lista_java(portao, "HOST_DO_ARQUIVO_NO_GITHUB", FONTE_PORTAO),
        "dominioDaCasa": constante_string(portao, "DOMINIO_DA_CASA", FONTE_PORTAO),
    }


def versoes_da_arvore():
    """versionCode, versionName e o nome canonico do pacote, do build.gradle."""
    texto = _ler_texto(FONTE_GRADLE)
    codigos = re.findall(r"^\s*versionCode\s+(\d+)\s*$", texto, re.MULTILINE)
    if len(set(codigos)) != 1:
        falhar(SAIDA_USO, "versionCode nao esta declarado uma so vez em %s: %r" % (FONTE_GRADLE.name, codigos))
    nomes = re.findall(r"^\s*versionName\s+['\"]([^'\"]+)['\"]\s*$", texto, re.MULTILINE)
    if len(set(nomes)) != 1:
        falhar(SAIDA_USO, "versionName nao esta declarado uma so vez em %s: %r" % (FONTE_GRADLE.name, nomes))
    padroes = [p for p in re.findall(r'output\.outputFileName\s*=\s*"([^"]+)"', texto) if "-release" in p]
    if len(set(padroes)) != 1:
        falhar(SAIDA_USO, "o nome do pacote de release nao esta declarado uma so vez em %s: %r"
               % (FONTE_GRADLE.name, padroes))
    padrao = padroes[0]
    if "${variant.versionName}" not in padrao:
        falhar(SAIDA_USO, "o nome do pacote de release em %s nao usa ${variant.versionName}: %r"
               % (FONTE_GRADLE.name, padrao))
    return {"versionCode": int(codigos[0]), "versionName": nomes[0],
            "padraoNome": padrao.replace("${variant.versionName}", "%s")}


def frasco_do_json():
    """O org.json declarado no build.gradle, do cache do Gradle."""
    declarado = _ler_texto(FONTE_GRADLE)
    versoes = re.findall(r"org\.json:json:([0-9A-Za-z.\-_]+)", declarado)
    base = Path.home() / ".gradle" / "caches" / "modules-2" / "files-2.1" / "org.json" / "json"
    if not base.is_dir():
        falhar(SAIDA_USO, "nao achei o cache do org.json em %s; o ManifestoDoCanal precisa dele "
                          "para compilar e conferir o manifesto" % base)
    candidatos = [c for c in base.glob("*/*/json-*.jar")
                  if "sources" not in c.name and "javadoc" not in c.name]
    if not candidatos:
        falhar(SAIDA_USO, "nenhum json-*.jar no cache do org.json (%s)" % base)
    if versoes:
        exato = [c for c in candidatos if c.parent.name == versoes[-1]]
        if exato:
            return exato[0]
    return sorted(candidatos)[-1]


# --------------------------------------------------------------------- pacote


def medir_apk(caminho, padrao_nome, version_name, sha_esperado, tamanho_esperado):
    """Mede o pacote e barra nome fora do canonico. Nada disso depende de rede."""
    arquivo = Path(caminho)
    if not arquivo.is_file():
        falhar(SAIDA_USO, "o pacote nao foi encontrado: %s" % arquivo)
    bruto = arquivo.read_bytes()
    if len(bruto) == 0:
        falhar(SAIDA_CONTRATO, "o pacote esta vazio (0 bytes)")

    nome_canonico = padrao_nome % version_name
    if arquivo.name != nome_canonico:
        falhar(SAIDA_CONTRATO,
               "o arquivo lido nao tem o nome canonico do pacote (%s); o endereco do canal nao "
               "pode apontar para outro nome" % nome_canonico)

    tamanho = len(bruto)
    sha = hashlib.sha256(bruto).hexdigest()
    if sha_esperado and sha_esperado.strip().lower() != sha:
        falhar(SAIDA_CONTRATO,
               "sha256 medido (%s) nao bate com o esperado (%s): o pacote lido nao e o que vai "
               "a release" % (sha, sha_esperado.strip().lower()))
    if tamanho_esperado is not None and tamanho_esperado != tamanho:
        falhar(SAIDA_CONTRATO,
               "tamanho medido (%d B) nao bate com o esperado (%d B)" % (tamanho, tamanho_esperado))
    return arquivo.name, tamanho, sha


def conferir_instante(valor):
    if len(valor) != 20 or valor[10] != "T" or valor[19] != "Z":
        falhar(SAIDA_CONTRATO,
               "published_at precisa ter o formato 2026-12-09T21:39:57Z (20 caracteres, T na "
               "posicao 10 e Z no fim); veio %r" % valor)
    try:
        datetime.strptime(valor, "%Y-%m-%dT%H:%M:%SZ")
    except ValueError:
        falhar(SAIDA_CONTRATO, "published_at nao e um instante valido: %r" % valor)


# --------------------------------------------------------------------- portao


def _esquema_e_host(url):
    texto = (url or "").lower()
    if texto.startswith("https://"):
        esquema = "https"
    elif texto.startswith("http://"):
        esquema = "http"
    else:
        return None, None
    resto = texto[len(esquema) + 3:]
    corte = len(resto)
    for marcador in ("/", "?", "#", "\\"):
        achado = resto.find(marcador)
        if achado >= 0 and achado < corte:
            corte = achado
    autoridade = resto[:corte]
    if not autoridade:
        return None, None
    porta = autoridade.rfind(":")
    if porta >= 0:
        autoridade = autoridade[:porta]
    return esquema, (autoridade or None)


def do_pacote(url, contrato):
    """O reflexo de PortaoDeHost.doPacote: o que o celular baixaria sem recusar."""
    esquema, host = _esquema_e_host(url)
    if host is None:
        return False
    if esquema == "http":
        return host in ("127.0.0.1", "localhost")
    dominio = contrato["dominioDaCasa"]
    if host == dominio or host.endswith("." + dominio):
        return True
    if host in contrato["hostsArquivo"]:
        return True
    if host != "github.com":
        return False
    caminho = (url or "").lower().split("://", 1)[1]
    barra = caminho.find("/")
    return barra >= 0 and caminho[barra + 1:].startswith(contrato["repoDaCasa"])


# --------------------------------------------------------------------- payload


def montar_payload(campos):
    """Payload canonico: a mesma ordem e a mesma forma compacta do canal do Gaspar."""
    payload = {}
    payload["appId"] = campos["appId"]
    payload["version"] = campos["version"]
    payload["channel"] = campos["canal"]
    if campos.get("published_at"):
        payload["published_at"] = campos["published_at"]
    payload["mandatory"] = bool(campos.get("mandatory", False))
    if campos.get("min_supported"):
        payload["min_supported"] = campos["min_supported"]
    if campos.get("notes_url"):
        payload["notes_url"] = campos["notes_url"]
    payload["releaseNotes"] = campos.get("releaseNotes", "")
    payload["assets"] = campos["assets"]
    bruto = json.dumps(payload, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    if not bruto.startswith(b"{"):
        falhar(SAIDA_CONTRATO, "payload montado fora do formato de objeto JSON")
    if b"\n" in bruto or b"\r" in bruto:
        falhar(SAIDA_CONTRATO, "payload com quebra de linha: o canal espera uma linha")
    return bruto


def montar_envelope(campos, payload, assinatura, key_id, contrato, envelope_velho=None):
    """Envelope na forma que o gateway devolve: indent=2, as chaves da casa em ordem.

    O base64 sai dos bytes que foram assinados, nao de uma segunda serializacao:
    os dois tem de ser a mesma coisa e so ha uma fonte para ela.

    Com envelope_velho a ordem das dez primeiras chaves e conferida contra o que ja
    esta publicado: se a casa mudar a forma do envelope, isto grita em vez de publicar
    um arquivo com as chaves fora de ordem.
    """
    assets = campos.get("assets") or {}
    setup = assets.get("windows-setup") or {}
    android = assets.get(contrato["asset"]) or {}
    origem = setup.get("url") or android.get("url")
    soma = setup.get("sha256") or android.get("sha256")
    envelope = {
        "payload": base64.b64encode(payload).decode("ascii"),
        "signature": base64.b64encode(assinatura).decode("ascii"),
        "key_id": key_id,
        "appId": campos["appId"],
        "version": campos["version"],
        "downloadUrl": origem,
        "sha256": soma,
        "releaseNotes": campos.get("releaseNotes", ""),
        "mandatory": bool(campos.get("mandatory", False)),
        "assets": assets,
    }
    for campo in ("min_supported", "notes_url", "published_at"):
        if campos.get(campo):
            envelope[campo] = campos[campo]
    if envelope_velho is not None:
        prefixo = list(envelope_velho)[:10]
        if list(envelope)[:len(prefixo)] != prefixo:
            falhar(SAIDA_CONTRATO, "ao mesclar, a ordem das chaves do envelope mudou: o que esta"
                                   " publicado e %s" % ", ".join(prefixo))
    bruto = json.dumps(envelope, ensure_ascii=False, indent=2).encode("utf-8")
    if len(bruto) > contrato["limite"]:
        falhar(SAIDA_CONTRATO, "o manifesto veio grande demais (%d bytes, teto %d)"
               % (len(bruto), contrato["limite"]))
    return bruto


def conferir_contrato(campos, contrato):
    """As regras do ManifestoDoCanal aplicadas antes de assinar, com nome de campo."""
    if campos["appId"] != contrato["appId"]:
        falhar(SAIDA_CONTRATO, "o manifesto e de outro produto: o app pede appId=%r" % contrato["appId"])
    if campos["canal"] != contrato["canal"]:
        falhar(SAIDA_CONTRATO, "o manifesto e de outro canal: o app pede channel=%r" % contrato["canal"])
    if not campos["version"]:
        falhar(SAIDA_CONTRATO, "manifesto sem versao")

    asset = campos["assets"].get(contrato["asset"])
    if asset is None:
        falhar(SAIDA_CONTRATO, "o manifesto sai sem o pacote android-apk que o celular procura")
    codigo = asset["version_code"]
    if codigo <= 0:
        falhar(SAIDA_CONTRATO, "version_code do pacote precisa ser inteiro positivo (veio %r)" % codigo)
    if not asset["version_name"]:
        falhar(SAIDA_CONTRATO, "version_name do pacote obrigatorio vazio no manifesto")

    sha = asset["sha256"]
    if len(sha) != DIGITOS_SHA256:
        falhar(SAIDA_CONTRATO, "sha256 precisa ter exatamente %d caracteres (veio %d)"
               % (DIGITOS_SHA256, len(sha)))
    if set(sha) - HEX_MINUSCULO:
        falhar(SAIDA_CONTRATO, "sha256 com caractere que nao e hexadecimal minusculo")
    if asset["size"] < 0:
        falhar(SAIDA_CONTRATO, "tamanho do pacote nao pode ser negativo")
    if not do_pacote(asset["url"], contrato):
        falhar(SAIDA_CONTRATO, "o endereco do pacote esta fora dos hosts que o PortaoDeHost "
                               "do app aceita: %s" % asset["url"])
    if "?" in asset["url"] or "#" in asset["url"]:
        falhar(SAIDA_CONTRATO, "o endereco do pacote nao pode trazer consulta nem fragmento")

    conferir_instante(campos["published_at"])
    if campos["releaseNotes"] is None:
        falhar(SAIDA_CONTRATO, "releaseNotes ausente no manifesto")


# --------------------------------------------------------------------- chave


def resolver_chave(args):
    if args.chave:
        return args.chave, "flag --chave"
    do_ambiente = os.environ.get(VARIAVEL_DA_CHAVE)
    if do_ambiente:
        return do_ambiente, "variavel " + VARIAVEL_DA_CHAVE
    return CAMINHO_PADRAO_DA_CHAVE, "caminho padrao do cofre do dono"


def _openssl():
    caminho = shutil.which("openssl")
    if not caminho:
        falhar(SAIDA_USO, "nao encontrei o openssl no PATH; ele assina e confere o Ed25519 sem "
                          "que a chave privada passe por este processo")
    return caminho


def _der_da_privada(caminho):
    """A publica DER (44 bytes) da privada. So o caminho entra no comando."""
    proc = subprocess.run([_openssl(), "pkey", "-in", caminho, "-pubout", "-outform", "DER"],
                          capture_output=True)
    if proc.returncode != 0 or not proc.stdout:
        falhar(SAIDA_USO,
               "a chave em %s nao e um PEM Ed25519 que o openssl le (esperado 'BEGIN PRIVATE "
               "KEY'); nada foi assinado e nada foi gravado" % caminho)
    return proc.stdout


def hex_do_spki(der):
    if len(der) < 32:
        falhar(SAIDA_CONTRATO, "a publica DER tem %d bytes e o Ed25519 da 44" % len(der))
    return der[-32:].hex()


def normalizar_publica(valor):
    """A crua em hexadecimal de qualquer forma que a casa escreve a publica."""
    texto = (valor or "").strip()
    if re.fullmatch(r"[0-9a-fA-F]{64}", texto):
        return texto.lower()
    origem = Path(texto)
    if origem.is_file():
        texto = origem.read_text(encoding="utf-8", errors="replace")
    sem_armadura = [linha for linha in texto.splitlines() if not linha.startswith("-----")]
    limpo = re.sub(r"\s+", "", "".join(sem_armadura))
    if not limpo:
        falhar(SAIDA_USO, "a chave publica informada esta vazia")
    try:
        der = base64.b64decode(limpo, validate=True)
    except (ValueError, TypeError):
        falhar(SAIDA_USO, "a chave publica informada nao e hexadecimal nem base64 de DER")
    return hex_do_spki(der)


def publica_da_arvore(contrato):
    return normalizar_publica(contrato["chaveHex"])


def conferir_chave(args, contrato):
    caminho, origem = resolver_chave(args)
    arquivo = Path(caminho)
    if not arquivo.is_file():
        print("[FALHA] chave do canal nao esta disponivel (%s): %s" % (origem, caminho))
        print("        nada foi assinado e nenhum latest.json foi gravado; o canal segue")
        print("        sem anuncio ate a chave existir.")
        print("        Aponte %s para a privada do canal ou informe --chave." % VARIAVEL_DA_CHAVE)
        raise Parada(SAIDA_USO)

    der = _der_da_privada(str(arquivo))
    obtida = hex_do_spki(der)
    esperada = normalizar_publica(args.publica_esperada) if args.publica_esperada else publica_da_arvore(contrato)
    if args.publica_esperada:
        print("[aviso] a publica conferida foi informada na linha de comando; isto existe para")
        print("        as provas de variante do portao, nao para publicar: o app de verdade so")
        print("        aceita a chave embutida em ManifestoDoCanal.")
    if obtida != esperada:
        falhar(SAIDA_USO,
               "a chave informada nao e a chave da casa: a publica que ela gera nao bate com a "
               "publica embutida no aplicativo. Nada foi assinado e nada foi gravado; um par "
               "novo nao serviria, porque o app so aceita a assinatura da chave que ele ja leva "
               "embutida")
    print("  [ok] a chave e a da casa (a publica que ela gera bate com a do app)")
    return str(arquivo), der


def pem_do_der(der):
    """O PEM publico a partir do SPKI DER que o proprio openssl devolveu."""
    if len(der) < 32:
        falhar(SAIDA_CONTRATO, "a publica DER tem %d bytes e o Ed25519 da 44" % len(der))
    base64_spki = base64.b64encode(der).decode("ascii")
    linhas = [base64_spki[i:i + 64] for i in range(0, len(base64_spki), 64)]
    return "-----BEGIN PUBLIC KEY-----\n" + "\n".join(linhas) + "\n-----END PUBLIC KEY-----\n"


def assinar(caminho_privada, dados, destino):
    proc = subprocess.run([_openssl(), "pkeyutl", "-sign", "-inkey", caminho_privada,
                           "-rawin", "-in", str(dados), "-out", str(destino)],
                          capture_output=True)
    if proc.returncode != 0:
        falhar(SAIDA_USO, "o openssl nao assinou os bytes; nada foi gravado no saida")
    assinatura = destino.read_bytes()
    if len(assinatura) != 64:
        falhar(SAIDA_USO, "a assinatura saiu com %d bytes e o Ed25519 da 64" % len(assinatura))
    return assinatura


def conferir_assinatura(publica_pem, dados, assinatura):
    proc = subprocess.run([_openssl(), "pkeyutl", "-verify", "-pubin", "-inkey", str(publica_pem),
                           "-rawin", "-in", str(dados), "-sigfile", str(assinatura)],
                          capture_output=True)
    return proc.returncode == 0


# --------------------------------------------------------------------- app


def classes_do_app():
    """Compila o nucleo do canal na maquina; o celular nao entra nisso.

    Devolve o diretorio das classes e o frasco do org.json: o ManifestoDoCanal
    precisa dele tanto para compilar quanto para rodar.
    """
    frasco = frasco_do_json()
    pronto = PASSOS / "app" / "br" / "com" / "caracore" / "pdv" / "sms" / "ManifestoDoCanal.class"
    if pronto.is_file():
        return PASSOS / "app", frasco
    if not shutil.which("javac") or not shutil.which("java"):
        falhar(SAIDA_USO, "nao achei o javac/java para compilar o canal do app e conferir o "
                          "manifesto de ponta a ponta")
    dir_classes = PASSOS / "app"
    dir_classes.mkdir(parents=True, exist_ok=True)
    fontes = [str(PACOTE_APP / nome) for nome in FONTES_DO_CANAL]
    proc = subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", str(dir_classes),
                           "-cp", str(frasco)] + fontes, capture_output=True)
    if proc.returncode != 0 or not pronto.is_file():
        falhar(SAIDA_CONTRATO, "nao compilei o canal do app (%d fontes) para conferir o manifesto"
               % len(fontes))
    return dir_classes, frasco


def conferir_com_o_app(corpo, chave_hex=None):
    """Ultima maos: o verificador do app de verdade sobre os bytes que viram arquivo."""
    dir_classes, frasco = classes_do_app()
    conferidor = PASSOS / "ConferidorDoCanal.java"
    conferidor.write_text(CONFERIDOR, encoding="ascii", newline="\n")
    proc = subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", str(dir_classes),
                           "-cp", str(dir_classes), str(conferidor)], capture_output=True)
    if proc.returncode != 0:
        falhar(SAIDA_CONTRATO, "nao compilei o conferidor do canal:\n        "
               + proc.stderr.decode("utf-8", "replace").strip())
    para_conferir = PASSOS / "manifesto-para-conferencia.bin"
    para_conferir.parent.mkdir(parents=True, exist_ok=True)
    para_conferir.write_bytes(corpo)
    classpath = os.pathsep.join([str(dir_classes), str(frasco)])
    comando = ["java", "-cp", classpath, "br.com.caracore.pdv.sms.ConferidorDoCanal",
               str(para_conferir)]
    if chave_hex:
        comando.append(chave_hex)
    proc = subprocess.run(comando, capture_output=True)
    saida = proc.stdout.decode("utf-8", "replace").strip()
    return proc.returncode == 0, saida


def gravar(caminho, corpo):
    destino = Path(caminho)
    destino.parent.mkdir(parents=True, exist_ok=True)
    destino.write_bytes(corpo)
    volta = destino.read_bytes()
    if volta != corpo:
        falhar(SAIDA_CONTRATO, "o arquivo gravado nao e identico ao que foi conferido")
    return destino


# --------------------------------------------------------------------- mesclar


def ler_manifesto_existente(caminho):
    arquivo = Path(caminho)
    if not arquivo.is_file():
        falhar(SAIDA_USO, "o manifesto a mesclar nao existe: %s" % arquivo)
    try:
        envelope = json.loads(arquivo.read_bytes().decode("utf-8"))
    except (ValueError, UnicodeDecodeError):
        falhar(SAIDA_CONTRATO, "o manifesto a mesclar nao e JSON: %s" % arquivo)
    if not isinstance(envelope, dict):
        falhar(SAIDA_CONTRATO, "o manifesto a mesclar nao e um objeto JSON")
    try:
        payload = json.loads(base64.b64decode(envelope.get("payload", ""), validate=True)
                             .decode("utf-8"))
    except (ValueError, TypeError, UnicodeDecodeError):
        falhar(SAIDA_CONTRATO, "o payload do manifesto a mesclar nao le")
    if not isinstance(payload, dict):
        falhar(SAIDA_CONTRATO, "o payload do manifesto a mesclar nao e um objeto")
    return envelope, payload


def mesclar(payload_existente, asset, contrato):
    """Entra o pacote do celular no manifesto que o computador ja anuncia."""
    if payload_existente.get("appId") != contrato["appId"]:
        falhar(SAIDA_CONTRATO, "o manifesto a mesclar e de outro produto (appId=%r)"
               % payload_existente.get("appId"))
    if payload_existente.get("channel") != contrato["canal"]:
        falhar(SAIDA_CONTRATO, "o manifesto a mesclar e de outro canal (channel=%r)"
               % payload_existente.get("channel"))
    assets = payload_existente.get("assets")
    if not isinstance(assets, dict) or not assets:
        falhar(SAIDA_CONTRATO, "o manifesto a mesclar nao traz assets")
    mesclado = dict(payload_existente)
    novos = dict(assets)
    novos[contrato["asset"]] = asset
    mesclado["assets"] = novos
    return mesclado


def conferir_mescla(payload_velho, mesclado, contrato):
    """Mesclar entra com o pacote do celular; nada do que ja estava la pode sair."""
    antes = payload_velho.get("assets") or {}
    depois = mesclado.get("assets") or {}
    for chave in antes:
        if depois.get(chave) != antes[chave]:
            falhar(SAIDA_CONTRATO, "ao mesclar, o asset %s do computador mudou de conteudo" % chave)
    ordem_antes = [k for k in antes]
    ordem_depois = [k for k in depois if k in antes]
    if ordem_depois != ordem_antes:
        falhar(SAIDA_CONTRATO, "ao mesclar, a ordem dos assets do computador mudou (%s)"
               % ", ".join(ordem_antes))
    if list(mesclado) != list(payload_velho):
        falhar(SAIDA_CONTRATO, "ao mesclar, a ordem dos campos do manifesto mudou: o que esta"
                               " publicado e %s" % ", ".join(payload_velho))
    print("  [ok] os %d assets que o computador ja anuncia sobreviveram na mesma ordem"
          % len(antes))


# --------------------------------------------------------------------- linha de comando


def argumentador():
    parser = argparse.ArgumentParser(
        prog="assinar_manifesto_do_canal.py",
        description="Assina o latest.json do canal de atualizacao do Gasparzinho.",
        epilog="A chave privada nunca e impressa nem copiada: so o caminho dela entra no openssl.")
    parser.add_argument("--apk", default=None, help="caminho do pacote Android da release")
    parser.add_argument("--version-code", type=int, default=None,
                        help="padrao: o versionCode do build.gradle")
    parser.add_argument("--version-name", default=None,
                        help="padrao: o versionName do build.gradle")
    parser.add_argument("--tag", default=None,
                        help="etiqueta da release Android (padrao: android-v<versionName>)")
    parser.add_argument("--published-at", default=None, help="2026-12-09T21:39:57Z")
    parser.add_argument("--notas", default="", help="releaseNotes opcional")
    parser.add_argument("--obrigatoria", action="store_true", help="mandatory=true no manifesto")
    parser.add_argument("--min-supported", default=None, help="piso de versao suportada (opcional)")
    parser.add_argument("--notes-url", default=None, help="onde ficam as notas da versao")
    parser.add_argument("--key-id", default=KEY_ID_PADRAO, help="etiqueta da chave (so nomeia)")
    parser.add_argument("--saida", default=None, help="padrao: build/canal/latest.json")
    parser.add_argument("--chave", default=None,
                        help="privada do canal (senao, %s)" % VARIAVEL_DA_CHAVE)
    parser.add_argument("--sha256-esperado", default=None, help="confere o sha256 medido contra este")
    parser.add_argument("--tamanho-esperado", type=int, default=None, help="confere o tamanho em bytes")
    parser.add_argument("--esperar-payload", default=None,
                        help="arquivo de referencia: o payload tem de ser identico byte a byte")
    parser.add_argument("--publica-esperada", default=None,
                        help="so para provas de variante: publica a conferir (hex, PEM ou base64)")
    parser.add_argument("--mesclar", default=None,
                        help="manifesto ja publicado: entra so o pacote do celular e o resto fica")
    parser.add_argument("--conferir", default=None,
                        help="confere um manifesto ja gravado com o verificador do app e sai")
    return parser


def main(argv=None):
    args = argumentador().parse_args(argv)
    try:
        return rodar(args)
    except Parada as parada:
        return parada.codigo
    except KeyboardInterrupt:
        print("[FALHA] interrompido; nada foi gravado no saida")
        return SAIDA_USO


def conferir_so(args):
    caminho = Path(args.conferir)
    if not caminho.is_file():
        falhar(SAIDA_USO, "o manifesto a conferir nao existe: %s" % caminho)
    contrato = contrato_da_arvore()
    chave_hex = normalizar_publica(args.publica_esperada) if args.publica_esperada else None
    aceito, saida = conferir_com_o_app(caminho.read_bytes(), chave_hex)
    for linha in saida.splitlines():
        print("  " + linha)
    if not aceito:
        return SAIDA_CONTRATO
    print("  [ok] o verificador do app aceitou este envelope"
          + (" (com a publica informada na linha de comando)" if chave_hex else " (com o pin da arvore)"))
    return SAIDA_GRAVOU


def rodar(args):
    if args.conferir:
        print("[1/2] lendo o contrato da arvore")
        contrato_da_arvore()
        print("[2/2] conferindo com o verificador do app")
        return conferir_so(args)

    contrato = contrato_da_arvore()
    versoes = versoes_da_arvore()
    print("[1/6] lendo o contrato da arvore")
    print("  appId            = %s" % contrato["appId"])
    print("  canal            = %s" % contrato["canal"])
    print("  pacote           = %s" % contrato["asset"])
    print("  teto do corpo    = %d bytes" % contrato["limite"])
    print("  chave publica    = %s..." % contrato["chaveHex"][:16])
    print("  versionCode      = %d / versionName %s" % (versoes["versionCode"], versoes["versionName"]))
    print("  nome canonico    = %s" % (versoes["padraoNome"] % versoes["versionName"]))

    if not args.apk:
        falhar(SAIDA_USO, "informe --apk com o caminho do pacote da release")
    codigo = versoes["versionCode"] if args.version_code is None else args.version_code
    nome = versoes["versionName"] if args.version_name is None else args.version_name
    tag = args.tag or (PREFIXO_DA_ETIQUETA + nome)
    if not args.published_at and not args.mesclar:
        falhar(SAIDA_USO, "informe --published-at no formato 2026-12-09T21:39:57Z")

    print("[2/6] medindo o pacote")
    arquivo_nome, tamanho, sha = medir_apk(args.apk, versoes["padraoNome"], nome,
                                           args.sha256_esperado, args.tamanho_esperado)
    repo = "chmulato/caracore-gasparzinho"
    if not repo.startswith(contrato["repoDaCasa"]):
        falhar(SAIDA_CONTRATO, "o repo da loja (%s) esta fora do caminho que o app aceita (%s...)"
               % (repo, contrato["repoDaCasa"]))
    url = "https://github.com/%s/releases/download/%s/%s" % (repo, tag, arquivo_nome)
    asset = {"version_code": codigo, "version_name": nome, "url": url, "sha256": sha, "size": tamanho}
    print("  apk              = %s" % arquivo_nome)
    print("  tamanho apk      = %d B" % tamanho)
    print("  sha256 apk       = %s" % sha)
    print("  version_code     = %d / version_name %s" % (codigo, nome))
    print("  etiqueta         = %s" % tag)
    print("  published_at     = %s" % (args.published_at or "o que ja esta no manifesto"))
    print("  url              = %s" % url)

    print("[3/6] conferindo as regras do app antes de assinar")
    envelope_velho = None
    if args.mesclar:
        envelope_velho, payload_velho = ler_manifesto_existente(args.mesclar)
        campos = mesclar(payload_velho, asset, contrato)
        campos["releaseNotes"] = args.notas or payload_velho.get("releaseNotes", "")
        key_id = args.key_id or str(envelope_velho.get("key_id") or KEY_ID_PADRAO)
        print("  mesclando em %s (assets ja la: %s)"
              % (args.mesclar, ", ".join(k for k in payload_velho.get("assets", {}) if k != contrato["asset"])))
        conferir_mescla(payload_velho, campos, contrato)
        anuncio = str(payload_velho.get("version") or "")
        if anuncio and anuncio != nome:
            print("  [aviso] o manifesto anuncia a versao %s e o pacote do celular e a %s; o app"
                  % (anuncio, nome))
            print("          compara o version_code do pacote, nao o anuncio, mas a casa publica")
            print("          um numero so para os dois produtos e vale conferir antes de ir ao ar.")
    else:
        campos = {
            "appId": contrato["appId"],
            "version": nome,
            "canal": contrato["canal"],
            "published_at": args.published_at,
            "mandatory": bool(args.obrigatoria),
            "releaseNotes": args.notas,
            "assets": {contrato["asset"]: asset},
        }
        if args.min_supported:
            campos["min_supported"] = args.min_supported
        if args.notes_url:
            campos["notes_url"] = args.notes_url
        key_id = args.key_id or KEY_ID_PADRAO
        print("  [aviso] sem --mesclar o arquivo sai somente com o pacote do celular; publicar")
        print("          assim apagaria os assets do computador (windows-setup, linux-deb).")
    campos["canal"] = contrato["canal"]
    campos["appId"] = contrato["appId"]
    campos.setdefault("version", nome)
    campos.setdefault("published_at", args.published_at)
    campos.setdefault("mandatory", bool(args.obrigatoria))
    campos.setdefault("releaseNotes", args.notas)
    conferir_contrato(campos, contrato)
    print("  [ok] o manifesto passa no ManifestoDoCanal (appId, channel, version, assets.%s,"
          " published_at)" % contrato["asset"])

    print("[4/6] montando o payload canonico")
    payload = montar_payload(campos)
    print("  bytes do payload = %d" % len(payload))
    if args.esperar_payload:
        referencia = Path(args.esperar_payload)
        if not referencia.is_file():
            falhar(SAIDA_USO, "o arquivo de referencia do payload nao existe: %s" % referencia)
        esperado = referencia.read_bytes()
        if esperado != payload:
            falhar(SAIDA_CONTRATO,
                   "o payload nao e identico byte a byte a %s (esperado %d B, montado %d B)"
                   % (referencia, len(esperado), len(payload)))
        print("  [ok] identico byte a byte a %s (%d B)" % (referencia.name, len(payload)))

    print("[5/6] assinando com a chave do canal")
    caminho_privada, der = conferir_chave(args, contrato)
    PASSOS.mkdir(parents=True, exist_ok=True)
    arquivo_payload = PASSOS / "payload.bin"
    arquivo_payload.write_bytes(payload)
    publica = hex_do_spki(der)
    arquivo_publica = PASSOS / "publica-da-casa.pem"
    arquivo_publica.write_text(pem_do_der(der), encoding="ascii", newline="\n")
    arquivo_assinatura = PASSOS / "assinatura.bin"
    assinatura = assinar(caminho_privada, arquivo_payload, arquivo_assinatura)
    print("  bytes assinados   = %d" % len(payload))
    print("  bytes assinatura  = %d" % len(assinatura))
    if not conferir_assinatura(arquivo_publica, arquivo_payload, arquivo_assinatura):
        falhar(SAIDA_CONTRATO, "a assinatura nao confere com a publica da casa; nada foi gravado "
                               "no saida")
    print("  [ok] a assinatura confere com a publica da casa")

    print("[6/6] conferindo com o verificador do app e gravando")
    corpo = montar_envelope(campos, payload, assinatura, key_id, contrato, envelope_velho)
    print("  bytes do envelope = %d" % len(corpo))
    aceito, saida = conferir_com_o_app(corpo, publica if args.publica_esperada else None)
    for linha in saida.splitlines():
        print("  " + linha)
    if not aceito:
        falhar(SAIDA_CONTRATO, "o verificador do app recusou o manifesto que ia virar o arquivo")
    saida_arquivo = Path(args.saida) if args.saida else PASSOS / "latest.json"
    destino = gravar(saida_arquivo, corpo)
    print("  [ok] gravado: %s (%d B)" % (destino, len(corpo)))
    print()
    print("[assinador do canal] manifesto pronto para a etiqueta Android %s." % tag)
    print("        Publicar e pedido a parte e nao acontece aqui: o canal do Gaspar e um so")
    print("        arquivo para o computador e para o celular, e publicar sem --mesclar apagaria")
    print("        os assets do desktop.")
    return SAIDA_GRAVOU


if __name__ == "__main__":
    sys.exit(main())
