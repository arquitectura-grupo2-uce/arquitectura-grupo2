package ec.edu.uce.pruebas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

import org.bson.Document;
import org.bson.types.Decimal128;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import com.mongodb.client.model.Updates;

import ec.edu.uce.camello.CamelloApplication;
import ec.edu.uce.camello.cuentas.SesionRepositorio;
import ec.edu.uce.camello.cuentas.seguridad.TokensDeSesion;
import ec.edu.uce.camello.dominio.cuentas.Rol;
import ec.edu.uce.camello.ofertas.CacheDeOfertas;

/** Crea estudiantes, negocios y ofertas para una prueba y limpia todas las bases de prueba al inicio. */
@SpringBootTest(classes = CamelloApplication.class)
@ActiveProfiles("test")
public abstract class PruebaConDatos {

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    @Qualifier("jdbcPostulaciones")
    protected JdbcTemplate jdbcPostulaciones;

    @Autowired
    @Qualifier("mongoOfertas")
    protected MongoDatabase mongoOfertas;

    @Autowired
    @Qualifier("mongoEmparejamiento")
    protected MongoDatabase mongoEmparejamiento;

    @Autowired
    protected StringRedisTemplate redis;

    @Autowired
    private SesionRepositorio sesiones;

    @Autowired
    private CacheDeOfertas cacheOfertas;

    @Autowired
    private TokensDeSesion tokens;

    @Autowired
    private WebApplicationContext contexto;

    protected MockMvc mockMvc;

    @BeforeEach
    void prepararPeticiones() {
        ApoyoDePruebas.limpiar(
                jdbcTemplate, jdbcPostulaciones, mongoOfertas, mongoEmparejamiento, redis);
        mockMvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    protected long crearCuenta(Rol rol, String nombre) {
        long cuentaId = jdbcTemplate.queryForObject("""
                INSERT INTO cuenta (rol, nombre, correo, correo_verificado, foto_url)
                VALUES (?, ?, ?, true, '/fotos/prueba.png')
                RETURNING id
                """, Long.class, rol.name(), nombre, UUID.randomUUID() + "@uce.edu.ec");
        String tabla = rol == Rol.ESTUDIANTE ? "estudiante" : "negocio";
        jdbcTemplate.update("INSERT INTO " + tabla + " (cuenta_id) VALUES (?)", cuentaId);
        return cuentaId;
    }

    /** Dani, el estudiante de los ejemplos resueltos del contrato. */
    protected long crearADani() {
        long dani = crearCuenta(Rol.ESTUDIANTE, "Dani Paredes");
        completarPerfil(dani, List.of("Computadoras", "Páginas web", "Excel", "Bases de datos"));
        mongoEmparejamiento.getCollection("estudiante").updateOne(
                Filters.eq("_id", dani),
                Updates.set("experiencia", new Document("SOPORTE_TECNICO", 1)),
                new com.mongodb.client.model.UpdateOptions().upsert(true));
        return dani;
    }

    protected void completarPerfil(long estudianteId, List<String> habilidades) {
        jdbcTemplate.update("""
                UPDATE estudiante
                SET carrera = 'Sistemas de Información', semestre = 7, fecha_nacimiento = '2004-05-10'
                WHERE cuenta_id = ?
                """, estudianteId);
        for (int i = 0; i < habilidades.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO estudiante_habilidad (estudiante_id, habilidad, orden) VALUES (?, ?, ?)
                    """, estudianteId, habilidades.get(i), i + 1);
        }
        List<String> elecciones = List.of("ARREGLAR", "ARREGLAR", "ARREGLAR", "CREAR", "ORGANIZAR", "ATENDER");
        for (int i = 0; i < elecciones.size(); i++) {
            jdbcTemplate.update("""
                    INSERT INTO eleccion (estudiante_id, ronda, gusto) VALUES (?, ?, ?)
                    """, estudianteId, i + 1, elecciones.get(i));
        }
    }

    protected void ponerSector(long estudianteId, String sector) {
        jdbcTemplate.update("UPDATE estudiante SET sector = ? WHERE cuenta_id = ?", sector, estudianteId);
    }

    protected void agregarClase(long estudianteId, String dia, String desde, String hasta, String materia) {
        jdbcTemplate.update("""
                INSERT INTO clase (estudiante_id, dia, desde, hasta, materia)
                VALUES (?, ?, ?::time, ?::time, ?)
                """, estudianteId, dia, desde, hasta, materia);
    }

    protected long crearNegocio(String nombre, String barrio) {
        long negocio = crearCuenta(Rol.EMPLEADOR, "Raúl Mena");
        jdbcTemplate.update("""
                UPDATE negocio
                SET nombre = ?, tipo = 'Librería', barrio = ?, direccion = 'Calle de Prueba N12-34'
                WHERE cuenta_id = ?
                """, nombre, barrio, negocio);
        return negocio;
    }

    protected long crearOferta(
            long negocioId, String titulo, String categoria, String dia, String desde, String hasta,
            String... habilidades) {
        return insertarOferta(negocioId, titulo, categoria, "SEMANAL", dia, null, desde, hasta, habilidades);
    }

    protected long crearOfertaDeUnDia(
            long negocioId, String titulo, String categoria, String fecha, String desde, String hasta,
            String... habilidades) {
        return insertarOferta(negocioId, titulo, categoria, "UNICO", null, fecha, desde, hasta, habilidades);
    }

    private long insertarOferta(
            long negocioId, String titulo, String categoria, String tipo, String dia, String fecha,
            String desde, String hasta, String... habilidades) {
        Document contador = mongoOfertas.getCollection("contador").findOneAndUpdate(
                Filters.eq("_id", "oferta"),
                Updates.inc("valor", 1L),
                new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
        long ofertaId = contador.getLong("valor");

        Document turno = new Document("tipo", tipo)
                .append("desde", desde)
                .append("hasta", hasta);
        if (dia != null) {
            turno.append("dia", dia);
        }
        if (fecha != null) {
            turno.append("fecha", fecha);
        }

        Document oferta = new Document()
                .append("_id", ofertaId)
                .append("negocioId", negocioId)
                .append("titulo", titulo)
                .append("descripcion", "Oferta creada para una prueba.")
                .append("categoria", categoria)
                .append("turno", turno)
                .append("pagoPorDia", new Decimal128(new BigDecimal("15")))
                .append("formaDePago", "EFECTIVO")
                .append("estado", "PUBLICADA")
                .append("publicadaEn", Date.from(Instant.now()))
                .append("habilidades", List.of(habilidades))
                .append("tareas", List.of());
        mongoOfertas.getCollection("oferta").insertOne(oferta);
        cacheOfertas.invalidarPublicadas();
        return ofertaId;
    }

    protected void cerrarOfertaEnBase(long ofertaId) {
        mongoOfertas.getCollection("oferta").updateOne(
                Filters.eq("_id", ofertaId),
                Updates.set("estado", "CERRADA"));
        cacheOfertas.invalidarPublicadas();
    }

    protected void cerrarTodasLasOfertasEnBase() {
        mongoOfertas.getCollection("oferta").updateMany(
                new Document(),
                Updates.set("estado", "CERRADA"));
        cacheOfertas.invalidarPublicadas();
    }

    protected String estadoDeOfertaEnBase(long ofertaId) {
        Document doc = mongoOfertas.getCollection("oferta")
                .find(Filters.eq("_id", ofertaId))
                .first();
        return doc == null ? null : doc.getString("estado");
    }

    protected String fotoDeOfertaEnBase(long ofertaId) {
        Document doc = mongoOfertas.getCollection("oferta")
                .find(Filters.eq("_id", ofertaId))
                .first();
        return doc == null ? null : doc.getString("fotoUrl");
    }

    protected long contarOfertasDeNegocio(long negocioId) {
        return mongoOfertas.getCollection("oferta")
                .countDocuments(Filters.eq("negocioId", negocioId));
    }

    protected List<String> habilidadesDeOfertaEnBase(long ofertaId) {
        Document doc = mongoOfertas.getCollection("oferta")
                .find(Filters.eq("_id", ofertaId))
                .first();
        return doc == null ? List.of() : doc.getList("habilidades", String.class, List.of());
    }

    protected List<String> tareasDeOfertaEnBase(long ofertaId) {
        Document doc = mongoOfertas.getCollection("oferta")
                .find(Filters.eq("_id", ofertaId))
                .first();
        return doc == null ? List.of() : doc.getList("tareas", String.class, List.of());
    }

    protected int contarBloquesOcupados(long estudianteId) {
        Document doc = mongoEmparejamiento.getCollection("estudiante")
                .find(Filters.eq("_id", estudianteId))
                .first();
        if (doc == null) {
            return 0;
        }
        return doc.getList("bloques", Document.class, List.of()).size();
    }

    protected int experienciaEnBase(long estudianteId, String categoria) {
        Document doc = mongoEmparejamiento.getCollection("estudiante")
                .find(Filters.eq("_id", estudianteId))
                .first();
        if (doc == null) {
            return 0;
        }
        Document experiencia = doc.get("experiencia", Document.class);
        if (experiencia == null) {
            return 0;
        }
        Number cantidad = (Number) experiencia.get(categoria);
        return cantidad == null ? 0 : cantidad.intValue();
    }

    /** Devuelve la cabecera Authorization de una sesión abierta en Redis para esa cuenta. */
    protected String sesionDe(long cuentaId, Rol rol) {
        Instant ahora = Instant.now();
        long sesionId = sesiones.reservarId();
        sesiones.crear(
                sesionId,
                cuentaId,
                UUID.randomUUID().toString(),
                ahora,
                ahora.plusSeconds(3600));
        return "Bearer " + tokens.emitirAcceso(cuentaId, sesionId, rol, ahora).token();
    }
}
