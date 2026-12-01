package com.leadflow.contactimport;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CsvRowValidatorTest {

    private final CsvRowValidator validator = new CsvRowValidator(new IndiaContactValidator(), 18, 100);

    @Test
    void validatesEachRowIndependentlyWithoutFailingValidRows() {
        String csv = """
                full_name,email,phone,age,state,postal_code
                Aarav Sharma,AARAV.SHARMA@Example.Test,+91 9876501001,31,Karnataka,560001
                ,missing.name@example.test,9876501012,30,KA,560003
                Bad Email,not-an-email,9876501011,33,KA,560002
                Short Phone,short@example.test,12345,34,DL,110002
                Underage User,young@example.test,9876501013,15,TN,600002
                NonNumeric Age,badage@example.test,9876501014,thirty,MH,400002
                Bad State,badstate@example.test,9876501016,37,ZZ,560004
                Bad Pin,badpin@example.test,9876501017,40,KA,5600
                Meera Nair,meera.nair@example.test,9876501002,28,KL,682001
                """;

        CsvRowValidator.ValidationResult result = validator.validate(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.totalRows()).isEqualTo(9);
        assertThat(result.validRows()).hasSize(2);
        assertThat(result.validRows().get(0).normalizedEmail()).isEqualTo("aarav.sharma@example.test");
        assertThat(result.validRows().get(0).normalizedPhone()).isEqualTo("+919876501001");
        assertThat(result.validRows().get(0).stateCode()).isEqualTo("KA");

        assertThat(result.errors()).hasSize(7);
        assertThat(result.errors())
                .extracting(CsvRowValidator.RowError::errorCode)
                .containsExactly(
                        "INVALID_FULL_NAME",
                        "INVALID_EMAIL",
                        "INVALID_PHONE",
                        "INVALID_AGE",
                        "INVALID_AGE",
                        "INVALID_STATE",
                        "INVALID_POSTAL_CODE"
                );
        assertThat(result.errors().get(0).rowNumber()).isEqualTo(3);
    }
}
