import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";

const RACINE = resolve(import.meta.dirname, "..");
const SYNC = readFileSync(resolve(RACINE, "scripts", "sync-web.mjs"), "utf8");
const DEBUT = SYNC.indexOf("  function confirmerCompte(wallet)");
const FIN = SYNC.indexOf("  function scanner()", DEBUT);

assert.ok(DEBUT >= 0 && FIN > DEBUT, "le flux de confirmation de liaison doit rester identifiable");
const LIAISON = SYNC.slice(DEBUT, FIN);

test("la confirmation montre l'identité renvoyée par le serveur", () => {
  const confirmation = LIAISON.slice(0, LIAISON.indexOf("  function reclamer"));
  assert.match(confirmation, /window\.confirm\(/);
  assert.match(confirmation, /String\(wallet\)/);
  assert.match(confirmation, /correspond au compte affiché sur ton ordinateur/);
});

test("annuler ne marque pas l'appareil et ne stocke pas le jeton", () => {
  const demande = LIAISON.indexOf("if (!confirmerCompte(d.wallet))");
  const retour = LIAISON.indexOf("return;", demande);
  const marqueur = LIAISON.indexOf("ACC.markDeviceLinked()", demande);
  const jeton = LIAISON.indexOf("ACC.writeToken", demande);

  assert.ok(demande >= 0, "la réponse serveur doit déclencher une confirmation explicite");
  assert.ok(retour > demande && retour < marqueur, "l'annulation doit retourner avant le marqueur persistant");
  assert.ok(retour < jeton, "l'annulation doit retourner avant l'écriture du jeton");
  assert.match(LIAISON.slice(demande, retour), /aucun compte n'a été enregistré/);
});

test("un appareil déjà lié est refusé avant la requête et avant le stockage", () => {
  const reclamation = LIAISON.indexOf("  function reclamer");
  const premiereGarde = LIAISON.indexOf("ACC.estAppareilLie()", reclamation);
  const requete = LIAISON.indexOf("fetch(window.FA_API_URL", reclamation);
  const confirmation = LIAISON.indexOf("if (!confirmerCompte(d.wallet))");
  const gardeFinale = LIAISON.indexOf("ACC.estAppareilLie()", confirmation);
  const marqueur = LIAISON.indexOf("ACC.markDeviceLinked()", gardeFinale);

  assert.ok(premiereGarde > reclamation && premiereGarde < requete, "une liaison existante ne doit pas consommer le QR");
  assert.ok(gardeFinale > confirmation && gardeFinale < marqueur, "un changement d'état tardif doit bloquer le stockage");
});

test("une liaison acceptée conserve les contrôles et l'ordre de stockage", () => {
  const confirmation = LIAISON.indexOf("if (!confirmerCompte(d.wallet))");
  const marqueur = LIAISON.indexOf("ACC.markDeviceLinked()", confirmation);
  const jeton = LIAISON.indexOf("ACC.writeToken", marqueur);
  const rechargement = LIAISON.indexOf("location.reload()", jeton);

  assert.match(LIAISON, /r\.status === 400 \|\| r\.status === 401/);
  assert.match(LIAISON, /r\.status === 429/);
  assert.ok(marqueur > confirmation && jeton > marqueur, "la confirmation doit précéder l'ordre de stockage historique");
  assert.ok(rechargement > jeton, "une liaison acceptée doit encore ouvrir la session liée");
});
