package com.oiltrack;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RestController
@RequestMapping("/api/oiltrack")
@CrossOrigin(origins = "*", methods = {RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.OPTIONS})
public class OilTrackController {

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private VehiculoRepository vehiculoRepository;

    @Autowired
    private ServicioRepository servicioRepository;

    @PostMapping("/servicios")
    public ResponseEntity<Object> registrarServicio(@RequestBody ServicioRequest request) {
        String telefonoLimpio = normalizarTelefono(request.getTelefonoCliente());
        String nombreLimpio = request.getNombreCliente() != null ? request.getNombreCliente().trim() : "";
        String placaLimpia = request.getPlaca() != null ? request.getPlaca().trim().toUpperCase() : "";

        Cliente cliente = clienteRepository.findByTelefono(request.getTelefonoCliente())
                .or(() -> clienteRepository.findByTelefono(telefonoLimpio))
                .orElseGet(() -> {
                    Cliente nuevo = new Cliente();
                    nuevo.setNombre(nombreLimpio);
                    nuevo.setTelefono(telefonoLimpio.isEmpty() ? request.getTelefonoCliente() : telefonoLimpio);
                    return clienteRepository.save(nuevo);
                });

        Vehiculo vehiculo = vehiculoRepository.findByPlaca(placaLimpia)
                .or(() -> vehiculoRepository.findByPlaca(request.getPlaca()))
                .orElseGet(() -> {
                    Vehiculo nuevoV = new Vehiculo();
                    nuevoV.setPlaca(placaLimpia);
                    nuevoV.setMarca(request.getMarca());
                    nuevoV.setModelo(request.getModelo());
                    nuevoV.setCliente(cliente);
                    return vehiculoRepository.save(nuevoV);
                });

        double total = request.getMontoTotal() != null ? Math.max(0.0, request.getMontoTotal()) : 0.0;
        double pagado = request.getMontoPagado() != null ? Math.max(0.0, request.getMontoPagado()) : total;

        Servicio servicio = new Servicio();
        servicio.setVehiculo(vehiculo);
        servicio.setTipoAceite(request.getTipoAceite());
        servicio.setKilometraje(request.getKilometraje());
        servicio.setProximoCambioKm(request.getProximoCambioKm());
        servicio.setObservaciones(request.getObservaciones());
        servicio.setFechaServicio(LocalDate.now());
        servicio.setMontoTotal(total);
        servicio.setMontoPagado(pagado);
        servicio.calcularSaldo();

        Servicio servicioGuardado = servicioRepository.save(servicio);

        // QR ahora apunta al número de celular del cliente (enlace directo a WhatsApp)
        String numCliente = normalizarTelefono(cliente.getTelefono());
        String qrData = numCliente.isEmpty() ? "" : "https://wa.me/" + numCliente;

        String whatsappUrl = construirEnlaceWhatsApp(
                cliente.getTelefono(),
                cliente.getNombre(),
                vehiculo.getPlaca(),
                servicioGuardado
        );

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("mensaje", "Servicio registrado con éxito");
        respuesta.put("servicio", servicioGuardado);
        respuesta.put("qrCodigo", qrData);
        respuesta.put("whatsappUrl", whatsappUrl);

        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/servicios")
    public List<Servicio> listarServicios() {
        return servicioRepository.findAll();
    }

    // ✅ AGREGADO: Endpoint para eliminar un servicio desde el Directorio
    @DeleteMapping("/servicios/{id}")
    public ResponseEntity<Void> eliminarServicio(@PathVariable Long id) {
        if (!servicioRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        servicioRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/resumen")
    public ResponseEntity<Object> obtenerResumen() {
        List<Servicio> servicios = servicioRepository.findAll();
        Set<Long> clientesIds = new LinkedHashSet<>();
        Set<Long> vehiculosIds = new LinkedHashSet<>();
        double totalFacturado = 0.0;
        double totalCobrado = 0.0;
        double totalCreditoPendiente = 0.0;

        for (Servicio s : servicios) {
            double total = s.getMontoTotal() != null ? s.getMontoTotal() : 0.0;
            double pagado = s.getMontoPagado() != null ? s.getMontoPagado() : total;
            double saldo = s.getSaldoPendiente() != null ? s.getSaldoPendiente() : Math.max(0.0, total - pagado);

            totalFacturado += total;
            totalCobrado += pagado;
            totalCreditoPendiente += saldo;

            if (s.getVehiculo() != null) {
                if (s.getVehiculo().getId() != null) {
                    vehiculosIds.add(s.getVehiculo().getId());
                }
                if (s.getVehiculo().getCliente() != null && s.getVehiculo().getCliente().getId() != null) {
                    clientesIds.add(s.getVehiculo().getCliente().getId());
                }
            }
        }

        Map<String, Object> resumen = new HashMap<>();
        resumen.put("totalServicios", servicios.size());
        resumen.put("totalClientes", clientesIds.size());
        resumen.put("totalVehiculos", vehiculosIds.size());
        resumen.put("totalFacturado", totalFacturado);
        resumen.put("totalCobrado", totalCobrado);
        resumen.put("totalCreditoPendiente", totalCreditoPendiente);
        return ResponseEntity.ok(resumen);
    }

    @GetMapping("/vehiculo/{placa}")
    public ResponseEntity<Object> obtenerHistorialPorPlaca(@PathVariable String placa) {
        Optional<Vehiculo> vehiculoOpt = vehiculoRepository.findByPlaca(placa.trim().toUpperCase());

        if (!vehiculoOpt.isPresent()) {
            return ResponseEntity.notFound().build();
        }

        Vehiculo vehiculo = vehiculoOpt.get();
        List<Servicio> historial = servicioRepository.findByVehiculo(vehiculo);

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("vehiculo", vehiculo);
        respuesta.put("historialServicios", historial);

        return ResponseEntity.ok(respuesta);
    }

    private String normalizarTelefono(String telefono) {
        if (telefono == null) {
            return "";
        }
        String soloDigitos = telefono.replaceAll("\\D", "");
        if (soloDigitos.length() == 9 && soloDigitos.startsWith("9")) {
            return "51" + soloDigitos;
        }
        return soloDigitos;
    }

    private String construirEnlaceWhatsApp(String telefono, String nombreCliente, String placa, Servicio servicio) {
        String numero = normalizarTelefono(telefono);
        double total = servicio.getMontoTotal() != null ? servicio.getMontoTotal() : 0.0;
        double pagado = servicio.getMontoPagado() != null ? servicio.getMontoPagado() : total;
        double saldo = servicio.getSaldoPendiente() != null ? servicio.getSaldoPendiente() : Math.max(0.0, total - pagado);

        StringBuilder mensaje = new StringBuilder();
        mensaje.append("OilTrack - Detalle de mantenimiento\n");
        if (nombreCliente != null && !nombreCliente.isBlank()) {
            mensaje.append("Cliente: ").append(nombreCliente.trim()).append("\n");
        }
        mensaje.append("Placa: ").append(placa).append("\n");
        if (servicio.getTipoAceite() != null && !servicio.getTipoAceite().isBlank()) {
            mensaje.append("Servicio/Aceite: ").append(servicio.getTipoAceite()).append("\n");
        }
        mensaje.append(String.format("Total: S/ %.2f%n", total));
        mensaje.append(String.format("Abono: S/ %.2f%n", pagado));
        mensaje.append(String.format("Credito pendiente: S/ %.2f", saldo));

        String encoded = URLEncoder.encode(mensaje.toString(), StandardCharsets.UTF_8);
        if (numero.isEmpty()) {
            return "https://wa.me/?text=" + encoded;
        }
        return "https://wa.me/" + numero + "?text=" + encoded;
    }

    public static class ServicioRequest {
        private String nombreCliente;
        private String telefonoCliente;
        private String placa;
        private String marca;
        private String modelo;
        private String tipoAceite;
        private Integer kilometraje;
        private Integer proximoCambioKm;
        private String observaciones;
        private Double montoTotal;
        private Double montoPagado;

        public String getNombreCliente() { return nombreCliente; }
        public void setNombreCliente(String nombreCliente) { this.nombreCliente = nombreCliente; }

        public String getTelefonoCliente() { return telefonoCliente; }
        public void setTelefonoCliente(String telefonoCliente) { this.telefonoCliente = telefonoCliente; }

        public String getPlaca() { return placa; }
        public void setPlaca(String placa) { this.placa = placa; }

        public String getMarca() { return marca; }
        public void setMarca(String marca) { this.marca = marca; }

        public String getModelo() { return modelo; }
        public void setModelo(String modelo) { this.modelo = modelo; }

        public String getTipoAceite() { return tipoAceite; }
        public void setTipoAceite(String tipoAceite) { this.tipoAceite = tipoAceite; }

        public Integer getKilometraje() { return kilometraje; }
        public void setKilometraje(Integer kilometraje) { this.kilometraje = kilometraje; }

        public Integer getProximoCambioKm() { return proximoCambioKm; }
        public void setProximoCambioKm(Integer proximoCambioKm) { this.proximoCambioKm = proximoCambioKm; }

        public String getObservaciones() { return observaciones; }
        public void setObservaciones(String observaciones) { this.observaciones = observaciones; }

        public Double getMontoTotal() { return montoTotal; }
        public void setMontoTotal(Double montoTotal) { this.montoTotal = montoTotal; }

        public Double getMontoPagado() { return montoPagado; }
        public void setMontoPagado(Double montoPagado) { this.montoPagado = montoPagado; }
    }
}