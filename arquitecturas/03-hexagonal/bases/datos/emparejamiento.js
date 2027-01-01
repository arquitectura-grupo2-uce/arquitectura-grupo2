// Datos de ejemplo para la base `emparejamiento` (MongoDB).
// Son los mismos datos y los mismos ids de datos/datos-ejemplo.sql, repartidos.
// Solo carga los datos si la colección estudiante está vacía; repetir no duplica ni pisa datos.

const base = db.getSiblingDB('emparejamiento');
const ahora = new Date();
const largo = (n) => Long.fromNumber(n);

const estudiantes = [
  {
    _id: largo(1),
    guardadas: [
      { ofertaId: largo(1), guardadaEn: ahora },
      { ofertaId: largo(7), guardadaEn: ahora },
    ],
    bloques: [],
    experiencia: { SOPORTE_TECNICO: Int32(2) },
    trabajosContados: [],
  },
  {
    _id: largo(2),
    guardadas: [{ ofertaId: largo(6), guardadaEn: ahora }],
    bloques: [],
    experiencia: { ATENCION_AL_PUBLICO: Int32(1) },
    // El trabajo 1 está TERMINADO y ya se sumó a su experiencia.
    trabajosContados: [largo(1)],
  },
  {
    _id: largo(3),
    guardadas: [{ ofertaId: largo(5), guardadaEn: ahora }],
    bloques: [
      {
        trabajoId: largo(2),
        titulo: 'Apoyo en fotografía para menú y redes',
        turno: { tipo: 'SEMANAL', dia: 'LUNES', desde: '10:00', hasta: '13:00' },
      },
      {
        trabajoId: largo(3),
        titulo: 'Apoyo en transmisión de recital acústico',
        turno: { tipo: 'UNICO', fecha: '2027-02-20', desde: '18:00', hasta: '21:00' },
      },
    ],
    experiencia: { FOTO_Y_REDES: Int32(3) },
    trabajosContados: [],
  },
  {
    _id: largo(4),
    guardadas: [{ ofertaId: largo(17), guardadaEn: ahora }],
    bloques: [],
    experiencia: { DATOS: Int32(1) },
    trabajosContados: [],
  },
];

if (base.estudiante.countDocuments({}) > 0) {
  print('La base emparejamiento ya tiene datos; no se recargan los datos de ejemplo.');
} else {
  for (const estudiante of estudiantes) {
    base.estudiante.updateOne({ _id: estudiante._id }, { $setOnInsert: estudiante }, { upsert: true });
  }
  print('Estudiantes cargados: ' + base.estudiante.countDocuments({}));
}
