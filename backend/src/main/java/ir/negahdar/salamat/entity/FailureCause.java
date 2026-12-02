package ir.negahdar.salamat.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "failure_causes")
public class FailureCause {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mode_id", nullable = false)
    private FailureMode mode;

    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, length = 300)
    private String name;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public FailureMode getMode() { return mode; }
    public void setMode(FailureMode mode) { this.mode = mode; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
