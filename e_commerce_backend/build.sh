#!/bin/sh
set -e
gcc -O2 -Wall -o server server.c
echo "Build OK: ./server"
