package com.oiltrack;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    List<Servicio> findByVehiculoOrderByFechaServicioDescIdDesc(Vehiculo vehiculo);
    List<Servicio> findAllByOrderByFechaServicioDescIdDesc();
    long countByVehiculo(Vehiculo vehiculo);
    long countByVehiculoCliente(Cliente cliente);
}
