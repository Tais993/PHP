#!/usr/bin/env bash
set -euo pipefail

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
shopt -s globstar nullglob

site_url=https://tais993.github.io/PHP/php
export_dir=build/exports/pdf
exported=0

for page in modules/*/pages/**/*.adoc; do
    module=${page#modules/}
    module=${module%%/*}
    relative_page=${page#modules/"$module"/pages/}
    # Antora keeps underscore-prefixed resources private.
    case "/$module/$relative_page" in
        */_*|*/.*) continue ;;
    esac

    module_url=$site_url
    if [[ $module != ROOT ]]; then
        module_url=$site_url/$module
    fi

    output=$export_dir/$module/${relative_page%.adoc}.pdf
    mkdir -p -- "$(dirname -- "$output")"
    asciidoctor-pdf --failure-level WARN \
        -r ./pdf/svg-text-spacing.rb \
        -a source-highlighter=rouge \
        -a "imagesdir=$PWD/modules/$module/images" \
        -a "relfileprefix=$module_url/" \
        -a relfilesuffix=.html \
        -o "$output" "$page"
    exported=$((exported + 1))
done

if (( exported == 0 )); then
    echo "No publishable Antora pages found" >&2
    exit 1
fi
