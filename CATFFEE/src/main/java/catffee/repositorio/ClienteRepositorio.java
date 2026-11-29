package catffee.repositorio;

import catffee.modelo.Cliente;
import catffee.util.ConexionBD;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.ArrayList;

public class ClienteRepositorio {

    private static final String ARCHIVO_RESPALDO = "clientes_respaldo.txt";

    public ArrayList<Cliente> listar() {
        ArrayList<Cliente> lista = new ArrayList<>();
        String sql = "SELECT id, nombre, correo, telefono FROM cliente ORDER BY nombre";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(aCliente(rs));
            }
        } catch (SQLException e) {
            System.err.println("Error al listar clientes: " + e.getMessage());
        }
        return lista;
    }

    public Cliente buscarPorId(String id) {
        String sql = "SELECT id, nombre, correo, telefono FROM cliente WHERE id = ?";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return aCliente(rs);
            }
        } catch (SQLException e) {
            System.err.println("Error al buscar cliente: " + e.getMessage());
        }
        return null;
    }

    // false si la cédula ya existe
    public boolean guardar(Cliente cliente) {
        String sql = "INSERT INTO cliente (id, nombre, correo, telefono) VALUES (?, ?, ?, ?)";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cliente.getId());
            ps.setString(2, cliente.getNombre());
            ps.setString(3, cliente.getCorreo());
            ps.setString(4, cliente.getTelefono());
            ps.executeUpdate();
            exportarRespaldo();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            System.err.println("Ya existe un cliente con esa cédula.");
        } catch (SQLException e) {
            System.err.println("Error al guardar cliente: " + e.getMessage());
        }
        return false;
    }

    public boolean actualizar(Cliente cliente) {
        String sql = "UPDATE cliente SET nombre = ?, correo = ?, telefono = ? WHERE id = ?";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, cliente.getNombre());
            ps.setString(2, cliente.getCorreo());
            ps.setString(3, cliente.getTelefono());
            ps.setString(4, cliente.getId());
            boolean ok = ps.executeUpdate() > 0;
            if (ok) exportarRespaldo();
            return ok;
        } catch (SQLException e) {
            System.err.println("Error al actualizar cliente: " + e.getMessage());
        }
        return false;
    }

    // Las ventas de ese cliente se conservan, solo quedan sin cliente (regla ON DELETE SET NULL)
    public boolean eliminar(String id) {
        String sql = "DELETE FROM cliente WHERE id = ?";
        try (Connection c = ConexionBD.obtenerConexion();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, id);
            boolean ok = ps.executeUpdate() > 0;
            if (ok) exportarRespaldo();
            return ok;
        } catch (SQLException e) {
            System.err.println("Error al eliminar cliente: " + e.getMessage());
        }
        return false;
    }

    private Cliente aCliente(ResultSet rs) throws SQLException {
        return new Cliente(rs.getString("id"), rs.getString("nombre"),
                           rs.getString("correo"), rs.getString("telefono"));
    }

    // Copia de seguridad en cache/clientes_respaldo.txt: id;nombre;correo;telefono
    private void exportarRespaldo() {
        ArrayList<String> lineas = new ArrayList<>();
        for (Cliente cl : listar()) {
            lineas.add(cl.getId() + ";" + cl.getNombre() + ";"
                     + cl.getCorreo() + ";" + cl.getTelefono());
        }
        RespaldoTxt.escribir(ARCHIVO_RESPALDO, lineas);
    }
}