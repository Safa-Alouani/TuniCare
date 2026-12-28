#!/bin/sh
# L'emulateur Firestore garde tout en memoire. Ce script sauvegarde les donnees dans le volume /data
# toutes les 30 secondes et a l'arret du conteneur, puis les recharge au demarrage.
PROJECT=${FIRESTORE_PROJECT_ID:?}

save() {
  rm -rf /data/new
  curl -fsS -o /dev/null -X POST "http://localhost:8200/emulator/v1/projects/$PROJECT:export" \
    -H 'Content-Type: application/json' \
    -d "{\"database\":\"projects/$PROJECT/databases/(default)\",\"export_directory\":\"/data\",\"export_name\":\"new\"}" \
    && [ -f /data/new/new.overall_export_metadata ] \
    && rm -rf /data/old && { [ ! -d /data/backup ] || mv /data/backup /data/old; } && mv /data/new /data/backup
}

stop() {
  save && echo "Donnees sauvegardees"
  kill "$emulator"
  wait "$emulator"
  exit 0
}

# Arret brutal pendant une sauvegarde : reprendre la precedente
[ -d /data/backup ] || { [ ! -d /data/old ] || mv /data/old /data/backup; }

set -- --host=0.0.0.0 --port=8200 --database-mode=firestore-native
if [ -f /data/backup/new.overall_export_metadata ]; then
  echo "Donnees rechargees"
  set -- "$@" --import-data=/data/backup/new.overall_export_metadata
fi
java -Duser.language=en -cp /google-cloud-sdk/platform/cloud-firestore-emulator/cloud-firestore-emulator.jar \
  com.google.cloud.datastore.emulator.firestore.CloudFirestore start "$@" &
emulator=$!
trap stop TERM INT

while kill -0 "$emulator" 2>/dev/null; do
  sleep 30 &
  wait $!
  save
done
exit 1
