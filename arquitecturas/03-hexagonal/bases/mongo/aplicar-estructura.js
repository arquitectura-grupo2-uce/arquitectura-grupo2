// Aplica a la base conectada el archivo db/mongo/<modulo>.json, que es un
// arreglo ordenado de comandos (create con validator, createIndexes).
// Repetirlo no falla: si la colección ya existe (código 48), usa collMod
// con el mismo validador y las mismas opciones de validación.

const fs = require('fs');
const modulo = db.getName().replace(/_pruebas$/, '');
const archivo = '/mongo/' + modulo + '.json';
const comandos = JSON.parse(fs.readFileSync(archivo, 'utf8'));

function ejecutar(comando) {
  let resultado;
  try {
    resultado = db.runCommand(comando);
  } catch (error) {
    if (comando.create && error.code === 48) {
      return ejecutarCollMod(comando);
    }
    throw error;
  }
  if (resultado.ok !== 1) {
    if (comando.create && resultado.code === 48) {
      return ejecutarCollMod(comando);
    }
    throw new Error('Falló ' + archivo + ': ' + JSON.stringify(resultado));
  }
  return resultado;
}

function ejecutarCollMod(comando) {
  const collMod = { collMod: comando.create };
  for (const campo of ['validator', 'validationLevel', 'validationAction']) {
    if (comando[campo] !== undefined) {
      collMod[campo] = comando[campo];
    }
  }
  const resultado = db.runCommand(collMod);
  if (resultado.ok !== 1) {
    throw new Error('Falló collMod en ' + archivo + ': ' + JSON.stringify(resultado));
  }
  return resultado;
}

for (const comando of comandos) {
  ejecutar(comando);
}
print('Estructura aplicada en ' + db.getName() + ' desde ' + archivo);
