#!/bin/bash
# Prepara la clave de App Store Connect a partir de los secretos y comprueba que tiene buena pinta.
# Nunca escribe la clave en pantalla. Uso: source tools/clave_apple.sh  (deja KEY, KEY_ID e ISSUER_ID)
umask 077
limpio() { printf '%s' "$1" | tr -d '[:space:]'; }
KEY_ID=$(limpio "$ASC_KEY_ID")
ISSUER_ID=$(limpio "$ASC_ISSUER_ID")
mal=0
aviso() { echo "::error::$1"; mal=1; }

[[ "$KEY_ID" =~ ^[A-Z0-9]{10}$ ]] || aviso "ASC_KEY_ID no parece un ID de clave: son 10 letras mayúsculas y números (tiene ${#KEY_ID})"
[[ "$ISSUER_ID" =~ ^[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}$ ]] || aviso "ASC_ISSUER_ID no parece el Issuer ID: es un código largo con guiones (tiene ${#ISSUER_ID} caracteres)"

# Vale el .p8 tal cual, sin cabeceras, en una sola línea, con saltos de Windows o en base64
cuerpo() { tr -d '\r' | sed -E 's/-----[A-Z ]+-----//g' | tr -d '[:space:]'; }
texto=$ASC_KEY_P8
if [[ "$texto" != *"PRIVATE KEY"* ]]; then
  dentro=$(limpio "$texto" | base64 --decode 2>/dev/null | tr -d '\0') || true
  [[ "$dentro" == *"PRIVATE KEY"* ]] && texto=$dentro
fi
KEY="${RUNNER_TEMP:-/tmp}/AuthKey_clave.p8"
{ echo "-----BEGIN PRIVATE KEY-----"; printf '%s' "$texto" | cuerpo | fold -w 64; echo; echo "-----END PRIVATE KEY-----"; } > "$KEY"
unset texto dentro
if ! openssl pkey -in "$KEY" -noout 2>/dev/null; then
  aviso "ASC_KEY_P8 no contiene una clave válida: hay que pegar todo el texto del fichero .p8 (tiene ${#ASC_KEY_P8} caracteres; lo normal son unos 257)"
fi
[ "$mal" = 0 ] || { rm -f "$KEY"; exit 1; }
