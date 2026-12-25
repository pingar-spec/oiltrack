package com.oiltrack;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "servicios")
public class Servicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "vehiculo_id", nullable = false)
    private Vehiculo vehiculo;

    private String tipoAceite;
    private Integer kilometraje;
    private Integer proximoCambioKm;
    private LocalDate fechaServicio;
    private String observaciones;

    private Double montoTotal = 0.0;
    private Double montoPagado = 0.0;
    private Double saldoPendiente = 0.0;

    public Servicio() {
    }

    @PrePersist
    @PreUpdate
    public void calcularSaldo() {
        double total = this.montoTotal != null ? this.montoTotal : 0.0;
        double pagado = this.montoPagado != null ? this.montoPagado : 0.0;
        this.montoTotal = total;
        this.montoPagado = pagado;
        this.saldoPendiente = Math.max(0.0, total - pagado);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Vehiculo getVehiculo() { return vehiculo; }
    public void setVehiculo(Vehiculo vehiculo) { this.vehiculo = vehiculo; }

    public String getTipoAceite() { return tipoAceite; }
    public void setTipoAceite(String tipoAceite) { this.tipoAceite = tipoAceite; }

    public Integer getKilometraje() { return kilometraje; }
    public void setKilometraje(Integer kilometraje) { this.kilometraje = kilometraje; }

    public Integer getProximoCambioKm() { return proximoCambioKm; }
    public void setProximoCambioKm(Integer proximoCambioKm) { this.proximoCambioKm = proximoCambioKm; }

    public LocalDate getFechaServicio() { return fechaServicio; }
    public void setFechaServicio(LocalDate fechaServicio) { this.fechaServicio = fechaServicio; }

    public String getObservaciones() { return observaciones; }
    public void setObservaciones(String observaciones) { this.observaciones = observaciones; }

    public Double getMontoTotal() { return montoTotal; }
    public void setMontoTotal(Double montoTotal) { this.montoTotal = montoTotal; }

    public Double getMontoPagado() { return montoPagado; }
    public void setMontoPagado(Double montoPagado) { this.montoPagado = montoPagado; }

    public Double getSaldoPendiente() { return saldoPendiente; }
    public void setSaldoPendiente(Double saldoPendiente) { this.saldoPendiente = saldoPendiente; }
}