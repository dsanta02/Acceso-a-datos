DROP PROCEDURE IF EXISTS sp_resumen_ticket;
DELIMITER //

CREATE PROCEDURE sp_resumen_ticket(IN p_referencia VARCHAR(40))
BEGIN
    SELECT referencia_ticket AS referencia,
           importe_total AS importe_total,
           COALESCE((SELECT SUM(importe)
                     FROM PAGO_VENTA
                     WHERE id_venta = (SELECT id
                                       FROM VENTA
                                       WHERE referencia_ticket = p_referencia)), 0.00)
               AS cobrado,
           COALESCE((SELECT SUM(importe_reintegrado)
                     FROM DEVOLUCION
                     WHERE id_linea IN (SELECT id
                                        FROM LINEA_VENTA
                                        WHERE id_venta = (SELECT id
                                                          FROM VENTA
                                                          WHERE referencia_ticket = p_referencia))), 0.00)
               AS devuelto,
           importe_total
             - COALESCE((SELECT SUM(importe_reintegrado)
                         FROM DEVOLUCION
                         WHERE id_linea IN (SELECT id
                                            FROM LINEA_VENTA
                                            WHERE id_venta = (SELECT id
                                                              FROM VENTA
                                                              WHERE referencia_ticket = p_referencia))), 0.00)
               AS pendiente_devolver
    FROM VENTA
    WHERE referencia_ticket = p_referencia;
END//

DELIMITER ;
