#!/bin/bash
# Puts out/ on a throwaway branch.
cd out && git init -q -b "$1" && git add -A && git -c user.name=ci -c user.email=ci@localhost commit -qm "$1" && git push -qf "$PUSH_TO" HEAD:"$1"
