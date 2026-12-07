package tz.go.tanroads.billing.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "customer")
public class Customer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    private String tin;
    private String name;
    private String customerType;
    private String region;
    private String phone;
    private String email;

    public Customer() { }
    public Customer(String tin, String name, String customerType, String region, String phone, String email) {
        this.tin = tin; this.name = name; this.customerType = customerType;
        this.region = region; this.phone = phone; this.email = email;
    }

    public Long getId() { return id; }
    public String getTin() { return tin; }
    public void setTin(String tin) { this.tin = tin; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCustomerType() { return customerType; }
    public void setCustomerType(String customerType) { this.customerType = customerType; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
