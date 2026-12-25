package com.oiltrack;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@RestController
@RequestMapping("/api/oiltrack")
@CrossOrigin(origins = "*")
public class OilTrackController {

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private VehiculoRepository vehiculoRepository;

    @Autowired
    private ServicioRepository servicioRepository;

    @PostConstruct
    @Transactional
    public void purgarHuerfanosAlInicio() {
        try {
            limpiarHuerfanosInterno();
        } catch (Exception ignored) {
        }
    }

    private Map<String, Integer> limpiarHuerfanosInterno() {
        int vehiculosBorrados = 0;
        for (Vehiculo v : vehiculoRepository.findAll()) {
            if (servicioRepository.countByVehiculo(v) == 0) {
                vehiculoRepository.delete(v);
                vehiculosBorrados++;
            }
        }
        vehiculoRepository.flush();

        int clientesBorrados = 0;
        for (Cliente c : clienteRepository.findAll()) {
            if (servicioRepository.countByVehiculoCliente(c) == 0) {
                try {
                    clienteRepository.delete(c);
                    clientesBorrados++;
                } catch (Exception ignored) {
                }
            }
        }
        clienteRepository.flush();

        Map<String, Integer> res = new HashMap<>();
        res.put("vehiculosBorrados", vehiculosBorrados);
        res.put("clientesBorrados", clientesBorrados);
        return res;
    }

    private BigDecimal calcularCredito(String rubro, BigDecimal precio) {
        if (precio == null || precio.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        String r = (rubro == null ? "ACEITE" : rubro).toUpperCase().trim();
        return switch (r) {
            case "LLANTAS" -> precio.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
            case "PRODUCTOS" -> precio.divide(new BigDecimal("30"), 2, RoundingMode.HALF_UP);
            default -> precio.multiply(new BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP);
        };
    }

    @PostMapping("/servicios")
    @Transactional
    public ResponseEntity<Object> registrarServicio(@RequestBody ServicioRequest request) {
        String placa = request.getPlaca() == null ? "" : request.getPlaca().trim().toUpperCase();
        String telefono = request.getTelefonoCliente() == null ? "" : request.getTelefonoCliente().trim();

        Optional<Vehiculo> vehiculoExistente = vehiculoRepository.findByPlaca(placa);
        Vehiculo vehiculo;
        Cliente cliente;

        if (vehiculoExistente.isPresent()) {
            vehiculo = vehiculoExistente.get();
            cliente = vehiculo.getCliente();
        } else {
            cliente = clienteRepository.findByTelefono(telefono)
                    .orElseGet(() -> {
                        Cliente nuevo = new Cliente();
                        nuevo.setNombre(request.getNombreCliente());
                        nuevo.setTelefono(telefono);
                        return clienteRepository.save(nuevo);
                    });

            Vehiculo nuevoV = new Vehiculo();
            nuevoV.setPlaca(placa);
            nuevoV.setMarca(request.getMarca());
            nuevoV.setModelo(request.getModelo());
            nuevoV.setCliente(cliente);
            vehiculo = vehiculoRepository.save(nuevoV);
        }

        String rubro = request.getRubro() == null || request.getRubro().isBlank()
                ? "ACEITE"
                : request.getRubro().toUpperCase().trim();

        BigDecimal precio = request.getPrecio() != null ? request.getPrecio() : BigDecimal.ZERO;
        BigDecimal credito = calcularCredito(rubro, precio);
        LocalDate fecha = LocalDate.now();
        String mesCiclo = YearMonth.from(fecha).toString();

        Servicio servicio = new Servicio();
        servicio.setVehiculo(vehiculo);
        servicio.setRubro(rubro);
        servicio.setPrecio(precio.setScale(2, RoundingMode.HALF_UP));
        servicio.setCreditoGenerado(credito);
        servicio.setMesCiclo(mesCiclo);
        servicio.setFechaServicio(fecha);
        servicio.setObservaciones(request.getObservaciones());

        if ("ACEITE".equals(rubro)) {
            servicio.setTipoAceite(request.getTipoAceite());
            servicio.setKilometraje(request.getKilometraje());
            servicio.setProximoCambioKm(request.getProximoCambioKm());
        } else {
            servicio.setTipoAceite(null);
            servicio.setKilometraje(null);
            servicio.setProximoCambioKm(null);
        }

        Servicio servicioGuardado = servicioRepository.save(servicio);
        long visitasVehiculo = servicioRepository.countByVehiculo(vehiculo);

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("mensaje", "Servicio registrado con exito");
        respuesta.put("servicio", servicioGuardado);
        respuesta.put("visitasVehiculo", visitasVehiculo);
        respuesta.put("creditoGenerado", credito);

        return ResponseEntity.ok(respuesta);
    }

    @GetMapping("/servicios")
    public List<Servicio> listarServicios() {
        return servicioRepository.findAllByOrderByFechaServicioDescIdDesc();
    }

    @DeleteMapping("/servicios/{id}")
    @Transactional
    public ResponseEntity<Object> eliminarServicio(@PathVariable Long id) {
        Optional<Servicio> servicioOpt = servicioRepository.findById(id);
        if (servicioOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Servicio servicio = servicioOpt.get();
        Vehiculo vehiculo = servicio.getVehiculo();
        Cliente cliente = (vehiculo != null) ? vehiculo.getCliente() : null;

        servicioRepository.delete(servicio);
        servicioRepository.flush();

        boolean vehiculoEliminado = false;
        boolean clienteEliminado = false;

        if (vehiculo != null && servicioRepository.countByVehiculo(vehiculo) == 0) {
            vehiculoRepository.delete(vehiculo);
            vehiculoRepository.flush();
            vehiculoEliminado = true;
        }

        if (cliente != null && servicioRepository.countByVehiculoCliente(cliente) == 0) {
            try {
                clienteRepository.delete(cliente);
                clienteRepository.flush();
                clienteEliminado = true;
            } catch (Exception ignored) {
            }
        }

        return ResponseEntity.ok(Map.of(
                "mensaje", "Registro eliminado correctamente",
                "id", id,
                "vehiculoEliminado", vehiculoEliminado,
                "clienteEliminado", clienteEliminado
        ));
    }

    @PostMapping("/limpiar-huerfanos")
    @Transactional
    public ResponseEntity<Object> limpiarHuerfanos() {
        return ResponseEntity.ok(limpiarHuerfanosInterno());
    }

    @GetMapping("/resumen")
    @Transactional
    public ResponseEntity<Object> obtenerResumen() {
        limpiarHuerfanosInterno();
        long totalClientes = clienteRepository.count();
        long totalVehiculos = vehiculoRepository.count();
        long totalServicios = servicioRepository.count();
        return ResponseEntity.ok(Map.of(
                "totalClientes", totalClientes,
                "totalVehiculos", totalVehiculos,
                "totalServicios", totalServicios
        ));
    }

    @GetMapping("/vehiculo/{placa}")
    public ResponseEntity<Object> obtenerHistorialPorPlaca(@PathVariable String placa) {
        Optional<Vehiculo> vehiculoOpt = vehiculoRepository.findByPlaca(placa.trim().toUpperCase());

        if (vehiculoOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Vehiculo vehiculo = vehiculoOpt.get();
        List<Servicio> historial = servicioRepository.findByVehiculoOrderByFechaServicioDescIdDesc(vehiculo);
        long totalVisitasCliente = servicioRepository.countByVehiculoCliente(vehiculo.getCliente());

        String ultimoAceite = historial.stream()
                .map(Servicio::getTipoAceite)
                .filter(a -> a != null && !a.isBlank())
                .findFirst()
                .orElse("");

        String mesActual = YearMonth.now().toString();
        LocalDate finMes = YearMonth.now().atEndOfMonth();

        List> creditosMesDetalle = new ArrayList<>();
        BigDecimal totalCreditoMes = BigDecimal.ZERO;

        for (Servicio s : historial) {
            String ciclo = s.getMesCiclo() != null
                    ? s.getMesCiclo()
                    : (s.getFechaServicio() != null ? YearMonth.from(s.getFechaServicio()).toString() : "");
            BigDecimal cred = s.getCreditoGenerado() != null ? s.getCreditoGenerado() : BigDecimal.ZERO;
            if (mesActual.equals(ciclo) && cred.compareTo(BigDecimal.ZERO) > 0) {
                totalCreditoMes = totalCreditoMes.add(cred);
                Map<String, Object> item = new HashMap<>();
                item.put("fecha", s.getFechaServicio());
                item.put("rubro", s.getRubro() != null ? s.getRubro() : "ACEITE");
                item.put("credito", cred);
                creditosMesDetalle.add(item);
            }
        }

        Map<String, Object> respuesta = new HashMap<>();
        respuesta.put("vehiculo", vehiculo);
        respuesta.put("historialServicios", historial);
        respuesta.put("totalVisitasVehiculo", historial.size());
        respuesta.put("totalVisitasCliente", totalVisitasCliente);
        respuesta.put("ultimoAceite", ultimoAceite);
        respuesta.put("creditosMesDetalle", creditosMesDetalle);
        respuesta.put("totalCreditoMes", totalCreditoMes.setScale(2, RoundingMode.HALF_UP));
        respuesta.put("mesActual", mesActual);
        respuesta.put("cierreMensual", finMes.toString());

        return ResponseEntity.ok(respuesta);
    }

    public static class ServicioRequest {
        private String nombreCliente;
        private String telefonoCliente;
        private String placa;
        private String marca;
        private String modelo;
        private String rubro;
        private String tipoAceite;
        private Integer kilometraje;
        private Integer proximoCambioKm;
        private BigDecimal precio;
        private String observaciones;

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

        public String getRubro() { return rubro; }
        public void setRubro(String rubro) { this.rubro = rubro; }

        public String getTipoAceite() { return tipoAceite; }
        public void setTipoAceite(String tipoAceite) { this.tipoAceite = tipoAceite; }

        public Integer getKilometraje() { return kilometraje; }
        public void setKilometraje(Integer kilometraje) { this.kilometraje = kilometraje; }

        public Integer getProximoCambioKm() { return proximoCambioKm; }
        public void setProximoCambioKm(Integer proximoCambioKm) { this.proximoCambioKm = proximoCambioKm; }

        public BigDecimal getPrecio() { return precio; }
        public void setPrecio(BigDecimal precio) { this.precio = precio; }

        public String getObservaciones() { return observaciones; }
        public void setObservaciones(String observaciones) { this.observaciones = observaciones; }
    }
}
