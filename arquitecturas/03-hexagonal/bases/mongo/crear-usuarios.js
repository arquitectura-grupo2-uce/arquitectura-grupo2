// Crea o actualiza los usuarios de cada módulo dentro de su base principal.
// Se ejecuta como administrador y puede repetirse sin duplicar usuarios.
// Cada usuario tiene readWrite y dbAdmin sobre su base principal y la de pruebas.

function asegurarUsuario(base, usuario, clave, basesPermitidas) {
  const destino = db.getSiblingDB(base);
  const roles = basesPermitidas.flatMap((nombre) => [
    { role: 'readWrite', db: nombre },
    { role: 'dbAdmin', db: nombre },
  ]);
  if (destino.getUser(usuario)) {
    destino.updateUser(usuario, { pwd: clave, roles });
  } else {
    destino.createUser({ user: usuario, pwd: clave, roles });
  }
}

asegurarUsuario('ofertas', 'ofertas', process.env.OFERTAS_BD_CLAVE, [
  'ofertas',
  'ofertas_pruebas',
]);
asegurarUsuario('emparejamiento', 'emparejamiento', process.env.EMPAREJAMIENTO_BD_CLAVE, [
  'emparejamiento',
  'emparejamiento_pruebas',
]);
