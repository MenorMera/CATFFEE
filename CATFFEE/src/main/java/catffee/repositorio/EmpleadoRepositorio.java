package catffee.repositorio;

import catffee.modelo.Administrador;
import catffee.modelo.Empleado;
import catffee.modelo.Vendedor;
import catffee.util.ConexionBD;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;

public class EmpleadoRepositorio {

    private static final String ARCHIVO_RESPALDO = "empleados_respaldo.txt";

    public ArrayList<Empleado> listar() {
        ArrayList<Empleado> lista = new ArrayList<>();
        String sql = "SELECT id, nombre, usuario, contrasena_hash, rol, activo FROM empleado ORDER BY nombre";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(aEmpleado(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error al listar empleados: " + e.getMessage());
        }
        return lista;
    }

    // Para el login: solo empleados activos
    public Empleado buscarPorUsuario(String usuario) {
        String sql = "SELECT id, nombre, usuario, contrasena_hash, rol, activo FROM empleado "
                   + "WHERE usuario = ? AND activo = TRUE";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return aEmpleado(rs);
            }
        } catch (SQLException e) {
            System.err.println("Error al buscar empleado: " + e.getMessage());
        }
        return null;
    }

    // false si el nombre de usuario ya existe
    public boolean guardar(Empleado empleado) {
        String sql = "INSERT INTO empleado (nombre, usuario, contrasena_hash, rol, acceso_total, activo) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            boolean admin = empleado instanceof Administrador;
            ps.setString(1, empleado.getNombre());
            ps.setString(2, empleado.getUsuario());
            ps.setString(3, empleado.getContrasenaHash());
            ps.setString(4, admin ? "Administrador" : "Vendedor");
            ps.setBoolean(5, admin);
            ps.setBoolean(6, empleado.isActivo());
            ps.executeUpdate();
            exportarRespaldo();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            System.err.println("Ya existe un empleado con ese usuario.");
        } catch (SQLException e) {
            System.err.println("Error al guardar empleado: " + e.getMessage());
        }
        return false;
    }

    public boolean actualizar(Empleado empleado) {
        String sql = "UPDATE empleado SET nombre = ?, usuario = ?, contrasena_hash = ?, "
                   + "rol = ?, acceso_total = ?, activo = ? WHERE id = ?";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            boolean admin = empleado instanceof Administrador;
            ps.setString(1, empleado.getNombre());
            ps.setString(2, empleado.getUsuario());
            ps.setString(3, empleado.getContrasenaHash());
            ps.setString(4, admin ? "Administrador" : "Vendedor");
            ps.setBoolean(5, admin);
            ps.setBoolean(6, empleado.isActivo());
            ps.setInt(7, empleado.getId());
            boolean ok = ps.executeUpdate() > 0;
            if (ok) exportarRespaldo();
            return ok;
        } catch (SQLException e) {
            System.err.println("Error al actualizar empleado: " + e.getMessage());
        }
        return false;
    }

    // Un empleado con ventas o compras no se puede borrar: se desactiva
    public boolean desactivar(int id) {
        String sql = "UPDATE empleado SET activo = FALSE WHERE id = ?";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            boolean ok = ps.executeUpdate() > 0;
            if (ok) exportarRespaldo();
            return ok;
        } catch (SQLException e) {
            System.err.println("Error al desactivar empleado: " + e.getMessage());
        }
        return false;
    }

    // Devuelve false si tiene ventas o compras asociadas (usar desactivar en ese caso)
    public boolean eliminar(int id) {
        String sql = "DELETE FROM empleado WHERE id = ?";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            boolean ok = ps.executeUpdate() > 0;
            if (ok) exportarRespaldo();
            return ok;
        } catch (SQLIntegrityConstraintViolationException e) {
            System.err.println("No se puede eliminar: el empleado tiene ventas o compras. Desactívalo.");
        } catch (SQLException e) {
            System.err.println("Error al eliminar empleado: " + e.getMessage());
        }
        return false;
    }

    private Empleado aEmpleado(ResultSet rs) throws SQLException {
        String rol = rs.getString("rol");
        Empleado e = "Administrador".equals(rol)
                   ? new Administrador(rs.getString("nombre"), rs.getString("usuario"), "")
                   : new Vendedor(rs.getString("nombre"), rs.getString("usuario"), "");
        e.setId(rs.getInt("id"));
        e.setContrasenaHash(rs.getString("contrasena_hash"));
        e.setActivo(rs.getBoolean("activo"));
        return e;
    }

    // Respaldo SIN contraseñas: id;nombre;usuario;rol;activo
    private void exportarRespaldo() {
        ArrayList<String> lineas = new ArrayList<>();
        for (Empleado e : listar()) {
            lineas.add(e.getId() + ";" + e.getNombre() + ";" + e.getUsuario() + ";"
                     + (e instanceof Administrador ? "Administrador" : "Vendedor") + ";"
                     + e.isActivo());
        }
        RespaldoTxt.escribir(ARCHIVO_RESPALDO, lineas);
    }
}