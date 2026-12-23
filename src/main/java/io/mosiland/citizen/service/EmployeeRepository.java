package io.mosiland.citizen.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Properties;
import java.util.UUID;

/** Writes only the existing certify.employee_info table. No schema generation or migration. */
@Repository
public class EmployeeRepository {
    private static final Logger log=LoggerFactory.getLogger(EmployeeRepository.class);
    private final Environment env;
    public EmployeeRepository(Environment env) { this.env=env; }

    public void save(EmployeeRegistrationService.Record record) {
        String url=env.getProperty("EMPLOYEE_DB_URL","");
        String user=env.getProperty("EMPLOYEE_DB_USERNAME","");
        String password=env.getProperty("EMPLOYEE_DB_PASSWORD","");
        if(!url.startsWith("jdbc:postgresql:")||user.isBlank()||password.isBlank())
            throw new EmployeeException("Employee database is not configured.");
        Properties properties=new Properties();
        properties.setProperty("user",user);properties.setProperty("password",password);
        properties.setProperty("connectTimeout","10");properties.setProperty("socketTimeout","20");
        try(Connection connection=DriverManager.getConnection(url,properties)) {
            connection.setAutoCommit(false);
            try {
                // Serialize portal submissions for the same token, including first-time inserts.
                try(PreparedStatement lock=statement(connection,"SELECT pg_advisory_xact_lock(hashtext(?))")) {
                    lock.setString(1,record.tokenId());lock.execute();
                }
                String id=findExisting(connection,record.tokenId());
                if(id==null) insert(connection,record);
                else update(connection,id,record);
                connection.commit();
            } catch(SQLException|RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch(SQLException e) {
            // Do not log SQL text, credentials, tokens or personal data.
            log.warn("Employee database write failed (SQL state {})",e.getSQLState());
            throw new EmployeeException("Employee information could not be saved. Contact your administrator.");
        }
    }
    private static PreparedStatement statement(Connection connection,String sql)throws SQLException {
        PreparedStatement statement=connection.prepareStatement(sql);
        statement.setQueryTimeout(15);
        return statement;
    }
    private String findExisting(Connection connection,String token)throws SQLException {
        try(PreparedStatement statement=statement(connection,
                "SELECT id,status_code,is_deleted,expired_on FROM certify.employee_info WHERE token_id=? FOR UPDATE")) {
            statement.setString(1,token);
            try(ResultSet rows=statement.executeQuery()) {
                if(!rows.next())return null;
                String id=rows.getString("id");
                Timestamp expiration=rows.getTimestamp("expired_on");
                LocalDateTime now=LocalDateTime.now(ZoneOffset.UTC);
                boolean active="ACTIVE".equals(rows.getString("status_code"))&&!rows.getBoolean("is_deleted")
                        &&(expiration==null||expiration.toLocalDateTime().isAfter(now));
                if(rows.next())throw new EmployeeException("Multiple employee records exist. Contact your administrator.");
                if(!active)throw new EmployeeException("Existing employee record is inactive or expired. Contact your employer.");
                return id;
            }
        }
    }
    private void insert(Connection conn,EmployeeRegistrationService.Record record)throws SQLException {
        String sql="""
            INSERT INTO certify.employee_info
            (id, date_of_birth, fullname, gender, face, id_type, employee_id, department,
             designation, email, mobile_number, issued_on, expired_on, token_id,
             status_code, cr_by, cr_dtimes, upd_by, upd_dtimes, is_deleted)
            VALUES (?, ?, ?, ?, ?, 'EMPLOYEE_ID', ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', ?, ?, ?, ?, false)
            """;
        try(PreparedStatement statement=statement(conn,sql)) {
            LocalDateTime now=LocalDateTime.now(ZoneOffset.UTC);
            statement.setString(1,UUID.randomUUID().toString());
            int i=bindDetails(statement,2,record);
            statement.setTimestamp(i++,Timestamp.valueOf(now));
            statement.setTimestamp(i++,Timestamp.valueOf(now.plusYears(1)));
            statement.setString(i++,record.tokenId());
            statement.setString(i++,"EMPLOYEE_PORTAL");statement.setTimestamp(i++,Timestamp.valueOf(now));
            statement.setString(i++,"EMPLOYEE_PORTAL");statement.setTimestamp(i,Timestamp.valueOf(now));
            if(statement.executeUpdate()!=1)throw new SQLException("Employee insert did not affect one row");
        }
    }
    private void update(Connection conn,String id,EmployeeRegistrationService.Record record)throws SQLException {
        // Keep the row ID, token, original issuance/expiry and creation audit fields unchanged.
        String sql="""
            UPDATE certify.employee_info SET date_of_birth=?, fullname=?, gender=COALESCE(?,gender), face=COALESCE(?,face),
            employee_id=?, department=?, designation=?, email=COALESCE(?,email), mobile_number=COALESCE(?,mobile_number),
            upd_by=?, upd_dtimes=? WHERE id=? AND token_id=? AND status_code='ACTIVE' AND is_deleted IS NOT TRUE
            """;
        try(PreparedStatement statement=statement(conn,sql)) {
            int i=bindDetails(statement,1,record);
            statement.setString(i++,"EMPLOYEE_PORTAL");statement.setTimestamp(i++,Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC)));
            statement.setString(i++,id);statement.setString(i,record.tokenId());
            if(statement.executeUpdate()!=1)throw new SQLException("Employee update did not affect one row");
        }
    }
    private static int bindDetails(PreparedStatement s,int i,EmployeeRegistrationService.Record record)throws SQLException {
        s.setString(i++,record.dateOfBirth());s.setString(i++,record.fullName());s.setString(i++,record.gender());s.setString(i++,record.face());
        s.setString(i++,record.employment().employeeId());s.setString(i++,record.employment().department());s.setString(i++,record.employment().designation());
        s.setString(i++,record.email());s.setString(i++,record.mobileNumber());
        return i;
    }
}
