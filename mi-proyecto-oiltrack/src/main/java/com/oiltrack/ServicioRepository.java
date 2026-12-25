package com.oiltrack;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    List<Servicio> findByVehiculoOrderByFechaServicioDescIdDesc(Vehiculo vehiculo);
    List<Servicio> findAllByOrderByFechaServicioDescIdDesc();
    long countByVehiculo(Vehiculo vehiculo);
    long countByVehiculoCliente(Cliente cliente);
}
