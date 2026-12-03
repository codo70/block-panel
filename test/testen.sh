#!/bin/bash
# Prueft die Schnittstelle gegen ein nachgebautes Geraet (kein echter Block noetig).
set -e; cd "$(dirname "$0")/.."; T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; J=~/android-build/jdk/bin
$J/javac -nowarn -encoding UTF-8 -d $T src/local/blockpanel/{Fs,Suche,Nacht,Naehe}.java test/Test.java
$J/java -Dstdout.encoding=UTF-8 -cp $T local.blockpanel.Test
