package com.mosinsa.address;

import com.mosinsa.order.DeliveryInfo;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 회원이 저장해 둔 배송지 (USER_ADDRESSES 테이블) */
@Entity
@Table(name = "USER_ADDRESSES")
public class UserAddress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ADDRESS_ID")
    private Long id;

    @Column(name = "USER_ID", nullable = false)
    private Long userId;

    /** 배송지 자리 (1~3). 같은 회원은 같은 자리를 두 번 쓸 수 없음 */
    @Column(name = "SLOT_NO", nullable = false)
    private int slotNo;

    @Column(name = "LABEL", nullable = false, length = 20)
    private String label;

    @Column(name = "RECEIVER_NAME", nullable = false, length = 50)
    private String receiverName;

    @Column(name = "RECEIVER_PHONE", nullable = false, length = 20)
    private String receiverPhone;

    @Column(name = "ZIP_CODE", nullable = false, length = 10)
    private String zipCode;

    @Column(name = "ADDRESS", nullable = false, length = 200)
    private String address;

    @Column(name = "ADDRESS_DETAIL", length = 200)
    private String addressDetail;

    @Column(name = "CREATED_AT", nullable = false)
    private LocalDateTime createdAt;

    protected UserAddress() {
    }

    public UserAddress(Long userId, int slotNo, String label, DeliveryInfo info) {
        this.userId = userId;
        this.slotNo = slotNo;
        this.label = label;
        this.receiverName = info.receiverName();
        this.receiverPhone = info.receiverPhone();
        this.zipCode = info.zipCode();
        this.address = info.address();
        this.addressDetail = info.addressDetail();
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public int getSlotNo() { return slotNo; }
    public String getLabel() { return label; }
    public String getReceiverName() { return receiverName; }
    public String getReceiverPhone() { return receiverPhone; }
    public String getZipCode() { return zipCode; }
    public String getAddress() { return address; }
    public String getAddressDetail() { return addressDetail; }
}
