#!/bin/bash
set -eu
cd "$(dirname "$0")"
mkdir -p work
fetch_source(){
  if [ ! -d "work/$1/.git" ]; then
    git init -q "work/$1"
    git -C "work/$1" remote add origin "$2"
  fi
  if ! git -C "work/$1" rev-parse --verify HEAD >/dev/null 2>&1; then
    git -C "work/$1" fetch --depth 1 origin "$3"
    git -C "work/$1" checkout --detach "$3"
  fi
  test "$(git -C "work/$1" rev-parse HEAD)" = "$3" || { echo "Unexpected revision in work/$1"; exit 1; }
}
fetch_source sd https://github.com/leejet/stable-diffusion.cpp.git 7138cbe990a5066eadf9fdfe76865cd031a4cb87
git -C work/sd submodule update --init --depth 1 ggml
fetch_source llama https://github.com/ggml-org/llama.cpp.git 075e6c75d97b12089026c8cfa78256ae3ba183da
