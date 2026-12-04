package com.example

import com.example.data.local.KeralaCorridors
import com.example.domain.DomainValidators
import com.example.domain.ShipmentStateMachine
import com.example.security.CredentialHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndDomainTest {

    @Test
    fun credentialHasher_saltsAndVerifiesWithoutPlaintextFallback() {
        val secret = "Dispatch#2026"
        val hash1 = CredentialHasher.hash(secret)
        val hash2 = CredentialHasher.hash(secret)

        // Random salts produce distinct hashes
        assertNotEquals(hash1, hash2)
        assertTrue(hash1.startsWith("pbkdf2_sha256$"))
        assertTrue(CredentialHasher.verify(secret, hash1))
        assertTrue(CredentialHasher.verify(secret, hash2))
        assertFalse(CredentialHasher.verify("WrongPass123", hash1))
        // Must strictly reject plaintext stored values
        assertFalse(CredentialHasher.verify(secret, secret))
    }

    @Test
    fun domainValidators_enforcesIndianLogisticsFormatsAndHttpsOnly() {
        assertTrue(DomainValidators.isValidPhone("9847002002"))
        assertFalse(DomainValidators.isValidPhone("1234567890"))
        assertFalse(DomainValidators.isValidPhone("98470"))

        assertTrue(DomainValidators.isValidEmail("dispatch@vahan.local"))
        assertFalse(DomainValidators.isValidEmail("not-an-email"))

        assertTrue(DomainValidators.isValidVehiclePlate("KL-07-CD-5678"))
        assertTrue(DomainValidators.isValidVehiclePlate("kl 09 ef 4410"))
        assertFalse(DomainValidators.isValidVehiclePlate("INVALID"))

        assertTrue(DomainValidators.isValidLicense("KL07-2022004192"))
        assertFalse(DomainValidators.isValidLicense("123"))

        assertTrue(DomainValidators.isValidPassword("Driver#2026"))
        assertFalse(DomainValidators.isValidPassword("123456"))
        assertFalse(DomainValidators.isValidPassword("onlyletters"))

        assertTrue(DomainValidators.isValidHttpsUrl("https://api.smartfleet.example/v1"))
        assertFalse(DomainValidators.isValidHttpsUrl("http://insecure.smartfleet.example/v1"))
        assertFalse(DomainValidators.isValidHttpsUrl("https://your-project.supabase.co"))
    }

    @Test
    fun shipmentStateMachine_blocksIllegalTransitionsAndUnauthorizedRoles() {
        assertTrue(ShipmentStateMachine.canTransition("assigned", "accepted"))
        assertTrue(ShipmentStateMachine.canTransition("accepted", "loading"))
        assertTrue(ShipmentStateMachine.canTransition("loading", "transit"))
        assertTrue(ShipmentStateMachine.canTransition("transit", "arriving"))
        assertTrue(ShipmentStateMachine.canTransition("arriving", "delivered"))

        // Illegal jumps blocked
        assertFalse(ShipmentStateMachine.canTransition("assigned", "delivered"))
        assertFalse(ShipmentStateMachine.canTransition("delivered", "transit"))
        assertFalse(ShipmentStateMachine.canTransition("cancelled", "accepted"))

        // RBAC enforcement
        assertTrue(ShipmentStateMachine.canRoleMutate("admin", "assigned"))
        assertFalse(ShipmentStateMachine.canRoleMutate("driver", "assigned"))
        assertFalse(ShipmentStateMachine.canRoleMutate("driver", "cancelled"))
        assertTrue(ShipmentStateMachine.canRoleMutate("driver", "accepted"))
    }

    @Test
    fun keralaCorridors_computesRealisticHighwayDistanceAndAllowance() {
        val kochi = KeralaCorridors.defaultHubs.first { it.code == "COK" }
        val kozhikode = KeralaCorridors.defaultHubs.first { it.code == "KKD" }
        val km = KeralaCorridors.estimateHighwayDistanceKm(kochi, kozhikode)
        val allowance = KeralaCorridors.calculateDriverAllowanceInr(km, 18.5)

        assertTrue("Expected COK->KKD highway estimate 150-240km, got $km", km in 150..240)
        assertTrue("Expected allowance >= 2000 INR, got $allowance", allowance >= 2000)
    }
}
